package com.campusevent.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusevent.common.context.UserContext;
import com.campusevent.common.enums.ActivityStatus;
import com.campusevent.common.enums.UserRole;
import com.campusevent.common.exception.BizException;
import com.campusevent.common.util.Pages;
import com.campusevent.mapper.ActivityMapper;
import com.campusevent.model.dto.ActivityCreateDTO;
import com.campusevent.model.dto.ActivityUpdateDTO;
import com.campusevent.model.entity.Activity;
import com.campusevent.model.vo.ActivityVO;
import com.campusevent.model.vo.PageVO;
import com.campusevent.service.ActivityService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

/**
 * 活动相关业务。规则对应 mvp.md §7.2。
 * <p>
 * 权限判断都在这一层完成：拦截器只保证「已登录」，
 * 「是不是组织者」「是不是这个活动的主人」在这里判断，抛 403。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ActivityServiceImpl implements ActivityService {

    private final ActivityMapper activityMapper;

    @Override
    public ActivityVO create(ActivityCreateDTO dto) {
        requireOrganizer();
        // 四段时间不构成有效链条时直接拒绝，否则报名窗口和列表展示都会错乱
        validateTimeOrder(dto);

        Activity activity = new Activity();
        // 组织者只能以自己的身份发布，不接受客户端传入 organizerId
        activity.setOrganizerId(UserContext.getUserId());
        activity.setTitle(dto.getTitle().trim());
        activity.setDescription(blankToEmpty(dto.getDescription()));
        activity.setCoverUrl(blankToEmpty(dto.getCoverUrl()));
        activity.setNotice(blankToEmpty(dto.getNotice()));
        // MVP 不限名额：total_quota 固定 NULL，第二阶段做名额限制时才写具体值
        activity.setTotalQuota(null);
        activity.setSignStartTime(dto.getSignStartTime());
        activity.setSignDeadline(dto.getSignDeadline());
        activity.setStartTime(dto.getStartTime());
        activity.setEndTime(dto.getEndTime());
        // 创建即发布，MVP 没有草稿态
        activity.setStatus(ActivityStatus.PUBLISHED.getCode());
        // created_at 不在这里赋值：交给数据库默认值，保证 created_at 与 updated_at
        // 出自同一个时钟。应用时钟和数据库时钟可能差几百毫秒，
        // 混用会出现"创建时间晚于更新时间"这种看起来像 bug 的数据。
        activityMapper.insert(activity);

        // 回查一次拿到数据库生成的时间字段，直接返回内存实体会是 null。
        // 主键没回填说明插入异常（自增键未返回），此时 selectById(null) 会抛底层异常，
        // 在这里兜住并转成统一的系统异常，便于从日志定位。
        Activity created = activity.getId() == null ? null : activityMapper.selectById(activity.getId());
        if (created == null) {
            log.error("创建活动后未取到主键或记录: organizerId={}, title={}",
                    activity.getOrganizerId(), activity.getTitle());
            throw new BizException(500, "系统异常");
        }
        log.info("创建活动: activityId={}, organizerId={}", created.getId(), created.getOrganizerId());
        return ActivityVO.from(created);
    }

    @Override
    public ActivityVO update(Long id, ActivityUpdateDTO dto) {
        Activity activity = loadOrThrow(id);
        requireOwner(activity);
        // 活动开始后禁止编辑：已报名的用户看到的信息不能事后变化
        if (!LocalDateTime.now().isBefore(activity.getStartTime())) {
            throw new BizException(409, "活动已开始，不可编辑");
        }

        // 只 set 这四个字段，不使用 updateById(activity)。
        // updateById 会把整个实体写回，包括从库里读出来的 status 和 created_at，
        // 与并发的下架请求同时执行时会互相覆盖：编辑会把 status 写回 0（活动复活），
        // 下架会把 title 写回旧值（编辑丢失）。
        String title = dto.getTitle().trim();
        String description = blankToEmpty(dto.getDescription());
        String coverUrl = blankToEmpty(dto.getCoverUrl());
        String notice = blankToEmpty(dto.getNotice());
        activityMapper.update(null, Wrappers.<Activity>lambdaUpdate()
                .eq(Activity::getId, id)
                .set(Activity::getTitle, title)
                .set(Activity::getDescription, description)
                .set(Activity::getCoverUrl, coverUrl)
                .set(Activity::getNotice, notice));

        log.info("编辑活动: activityId={}, userId={}", id, UserContext.getUserId());
        // 重新查一次再返回，保证响应里的 status 等字段是库里的真实值
        // （期间可能有并发的下架请求生效）
        return ActivityVO.from(activityMapper.selectById(id));
    }

    @Override
    public void offline(Long id) {
        Activity activity = loadOrThrow(id);
        requireOwner(activity);
        if (ActivityStatus.OFFLINE.matches(activity.getStatus())) {
            // 幂等：已下架再点一次也返回成功，避免前端重复提交时弹出无意义的报错
            return;
        }

        // 同样只改状态这一列，不把 title 等字段写回，
        // 否则会覆盖掉并发中的编辑请求
        activityMapper.update(null, Wrappers.<Activity>lambdaUpdate()
                .eq(Activity::getId, id)
                .set(Activity::getStatus, ActivityStatus.OFFLINE.getCode()));

        log.info("下架活动: activityId={}, userId={}", id, UserContext.getUserId());
    }

    @Override
    public PageVO<ActivityVO> list(long page, long size) {
        Page<Activity> query = Pages.of(page, size);
        Page<Activity> result = activityMapper.selectPage(query,
                Wrappers.<Activity>lambdaQuery()
                        // 只返回已发布
                        .eq(Activity::getStatus, ActivityStatus.PUBLISHED.getCode())
                        // 且尚未结束。已结束的活动不进列表，但详情仍可访问（见 detail）
                        .ge(Activity::getEndTime, LocalDateTime.now())
                        // 同一开始时间的活动用 id 兜底，保证分页稳定：
                        // 只按 start_time 排序时，相同值的行顺序不确定，翻页可能重复或漏掉
                        .orderByAsc(Activity::getStartTime)
                        .orderByAsc(Activity::getId));
        return PageVO.of(result, toVOList(result.getRecords()));
    }

    @Override
    public ActivityVO detail(Long id) {
        Activity activity = activityMapper.selectById(id);
        // 已下架的活动对普通用户等同于不存在，统一 404，不额外暴露「存在但被下架」这个信息
        if (activity == null || !ActivityStatus.PUBLISHED.matches(activity.getStatus())) {
            throw new BizException(404, "活动不存在");
        }
        return ActivityVO.from(activity);
    }

    @Override
    public PageVO<ActivityVO> myActivities(long page, long size) {
        requireOrganizer();
        Page<Activity> query = Pages.of(page, size);
        Page<Activity> result = activityMapper.selectPage(query,
                Wrappers.<Activity>lambdaQuery()
                        // 组织者视角：自己的全部活动，含已下架和已结束，用于管理
                        .eq(Activity::getOrganizerId, UserContext.getUserId())
                        // 同一秒创建的活动 created_at 相同，用 id 兜底保证分页稳定
                        .orderByDesc(Activity::getCreatedAt)
                        .orderByDesc(Activity::getId));
        return PageVO.of(result, toVOList(result.getRecords()));
    }

    private Activity loadOrThrow(Long id) {
        Activity activity = activityMapper.selectById(id);
        if (activity == null) {
            throw new BizException(404, "活动不存在");
        }
        return activity;
    }

    /**
     * 仅组织者（role=1）可创建活动、查看自己创建的活动。
     */
    private void requireOrganizer() {
        if (!Objects.equals(UserContext.getRole(), UserRole.ORGANIZER.getCode())) {
            throw new BizException(403, "无权限操作");
        }
    }

    /**
     * 只有活动的主人能编辑、下架、查看报名名单。
     */
    private void requireOwner(Activity activity) {
        if (!Objects.equals(activity.getOrganizerId(), UserContext.getUserId())) {
            throw new BizException(403, "无权限操作");
        }
    }

    /**
     * 校验时间链：sign_start_time < sign_deadline <= start_time < end_time。
     * 三段分开判断，是为了给出具体是哪一段出错，而不是笼统的「参数错误」。
     */
    private void validateTimeOrder(ActivityCreateDTO dto) {
        if (!dto.getSignStartTime().isBefore(dto.getSignDeadline())) {
            throw new BizException(400, "报名截止时间必须晚于报名开始时间");
        }
        if (dto.getSignDeadline().isAfter(dto.getStartTime())) {
            throw new BizException(400, "活动开始时间不能早于报名截止时间");
        }
        if (!dto.getStartTime().isBefore(dto.getEndTime())) {
            throw new BizException(400, "活动结束时间必须晚于活动开始时间");
        }
    }

    private static List<ActivityVO> toVOList(List<Activity> activities) {
        return activities.stream().map(ActivityVO::from).toList();
    }

    /**
     * 可选字段入库统一存空串而不是 null，避免前端拿到 null 还要判空。
     */
    private static String blankToEmpty(String value) {
        return value == null ? "" : value.trim();
    }
}
