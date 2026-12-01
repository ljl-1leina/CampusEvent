package com.campusevent.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusevent.common.context.UserContext;
import com.campusevent.common.enums.ActivityStatus;
import com.campusevent.common.exception.BizException;
import com.campusevent.common.util.Pages;
import com.campusevent.mapper.ActivityMapper;
import com.campusevent.mapper.RegistrationMapper;
import com.campusevent.mapper.UserMapper;
import com.campusevent.model.dto.RegistrationCreateDTO;
import com.campusevent.model.entity.Activity;
import com.campusevent.model.entity.Registration;
import com.campusevent.model.entity.User;
import com.campusevent.model.vo.ActivityVO;
import com.campusevent.model.vo.MyRegistrationVO;
import com.campusevent.model.vo.PageVO;
import com.campusevent.model.vo.RegistrationVO;
import com.campusevent.service.RegistrationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 报名相关业务。规则对应 mvp.md §7.3。
 * <p>
 * 核心不变式：一个用户在一个活动下最多一条记录，由 uk_activity_user 唯一索引保证。
 * 取消报名是物理删除，重新报名是新插入——所以表里始终只有「当前有效的报名」，
 * 任何统计都不需要再额外过滤状态。
 * <p>
 * MVP 不限名额，这里没有任何库存判断；第二阶段启用 total_quota 时会在此处加原子扣减。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RegistrationServiceImpl implements RegistrationService {

    private final ActivityMapper activityMapper;

    private final RegistrationMapper registrationMapper;

    private final UserMapper userMapper;

    @Override
    public void register(Long activityId, RegistrationCreateDTO dto) {
        Long userId = UserContext.getUserId();

        // 已下架的活动等同于不存在，不允许报名
        Activity activity = activityMapper.selectById(activityId);
        if (activity == null || !ActivityStatus.PUBLISHED.matches(activity.getStatus())) {
            throw new BizException(404, "活动不存在");
        }

        // 报名窗口左闭右开：[sign_start_time, sign_deadline)
        LocalDateTime now = LocalDateTime.now();
        if (now.isBefore(activity.getSignStartTime())) {
            throw new BizException(400, "报名未开始");
        }
        if (!now.isBefore(activity.getSignDeadline())) {
            throw new BizException(400, "报名已截止");
        }

        // 手机号不从入参接收，取登录账号的，避免替别人报名时填错号码
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BizException(401, "请先登录");
        }

        Registration registration = new Registration();
        registration.setActivityId(activityId);
        registration.setUserId(userId);
        // @Size 校验的是原始字符串，"  李  " 能通过 min=2，trim 之后只剩一个字。
        // 所以 trim 完必须再判一次长度，不能只依赖 DTO 上的注解。
        String realName = dto.getRealName().trim();
        if (realName.length() < 2 || realName.length() > 20) {
            throw new BizException(400, "真实姓名需为 2-20 个字符");
        }
        registration.setRealName(realName);
        registration.setStudentNo(dto.getStudentNo().trim());
        registration.setRemark(dto.getRemark() == null ? "" : dto.getRemark().trim());
        registration.setPhone(user.getPhone());
        // created_at 不赋值，交给数据库默认值：报名时间即插入时刻，
        // 且与 updated_at 出自同一个时钟，避免应用时钟与数据库时钟不一致

        try {
            registrationMapper.insert(registration);
        } catch (DuplicateKeyException e) {
            // 不做「先查再插」：一次 insert 加唯一索引既是去重也是并发保护，
            // 同一用户并发提交两次时不会产生两条记录
            throw new BizException(409, "已报名");
        }

        log.info("报名成功: activityId={}, userId={}", activityId, userId);
    }

    @Override
    public void cancel(Long activityId) {
        Long userId = UserContext.getUserId();

        // 直接按条件删除，用影响行数判断结果。
        // 不先查活动：取消成功是常见路径，没必要为了区分两种 404 多一次查询。
        int affected = registrationMapper.delete(
                Wrappers.<Registration>lambdaQuery()
                        .eq(Registration::getActivityId, activityId)
                        .eq(Registration::getUserId, userId));
        if (affected > 0) {
            log.info("取消报名: activityId={}, userId={}", activityId, userId);
            return;
        }

        // 只有失败时才回查活动，用来区分「活动不存在」和「没报过名」
        if (activityMapper.selectById(activityId) == null) {
            throw new BizException(404, "活动不存在");
        }
        // 没报过名，或已经取消过（记录已删），都归为这一种情况
        throw new BizException(404, "报名记录不存在");
    }

    @Override
    public List<MyRegistrationVO> myRegistrations() {
        Long userId = UserContext.getUserId();

        List<Registration> registrations = registrationMapper.selectList(
                Wrappers.<Registration>lambdaQuery()
                        .eq(Registration::getUserId, userId)
                        // 同一秒内提交的报名 created_at 相同，必须用 id 兜底排序，
                        // 否则顺序不确定
                        .orderByDesc(Registration::getCreatedAt)
                        .orderByDesc(Registration::getId));
        if (registrations.isEmpty()) {
            return List.of();
        }

        // 一次性把关联活动查出来再按 id 组装，避免每条报名都查一次活动（N+1）
        Set<Long> activityIds = registrations.stream()
                .map(Registration::getActivityId)
                .collect(Collectors.toSet());
        Map<Long, Activity> activityMap = activityMapper.selectBatchIds(activityIds).stream()
                .collect(Collectors.toMap(Activity::getId, Function.identity()));

        return registrations.stream().map(registration -> {
            MyRegistrationVO vo = new MyRegistrationVO();
            vo.setId(registration.getId());
            vo.setCreatedAt(registration.getCreatedAt());
            vo.setRealName(registration.getRealName());
            vo.setStudentNo(registration.getStudentNo());
            vo.setRemark(registration.getRemark());
            // 活动已下架甚至已结束也照常返回，由 activity.status 体现，
            // 让用户能看到「我报过的活动现在怎么样了」
            Activity activity = activityMap.get(registration.getActivityId());
            if (activity != null) {
                vo.setActivity(ActivityVO.from(activity));
            }
            return vo;
        }).toList();
    }

    @Override
    public PageVO<RegistrationVO> listByActivity(Long activityId, long page, long size) {
        Activity activity = activityMapper.selectById(activityId);
        if (activity == null) {
            throw new BizException(404, "活动不存在");
        }
        // 名单涉及其他用户的手机号，只给活动组织者本人看
        if (!Objects.equals(activity.getOrganizerId(), UserContext.getUserId())) {
            throw new BizException(403, "无权限操作");
        }

        Page<Registration> query = Pages.of(page, size);
        Page<Registration> result = registrationMapper.selectPage(query,
                Wrappers.<Registration>lambdaQuery()
                        .eq(Registration::getActivityId, activityId)
                        // 按报名时间升序，即报名先后顺序；同一秒的用 id 兜底，
                        // 保证分页结果稳定、翻页不会重复或漏人
                        .orderByAsc(Registration::getCreatedAt)
                        .orderByAsc(Registration::getId));

        return PageVO.of(result, result.getRecords().stream().map(RegistrationVO::from).toList());
    }
}
