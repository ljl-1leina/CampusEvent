package com.campusevent.controller;

import com.campusevent.common.result.Result;
import com.campusevent.model.dto.ActivityCreateDTO;
import com.campusevent.model.dto.ActivityUpdateDTO;
import com.campusevent.model.vo.ActivityVO;
import com.campusevent.model.vo.PageVO;
import com.campusevent.service.ActivityService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 活动接口。
 * <p>
 * 注意路径不是全部挂在 /api/activity 下：「我创建的活动」放在 /api/user/activities。
 * 原来叫 /api/activity/mine，虽然 Spring 能按「字面量优先于路径变量」正确路由到它，
 * 但登录拦截器是按路径正则放行公开接口的，无法区分子路径，容易出现误放行。
 */
@Tag(name = "活动", description = "组织者发布与管理活动；列表与详情公开")
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class ActivityController {

    private final ActivityService activityService;

    @Operation(summary = "创建活动",
            description = "仅组织者。创建即发布，MVP 不限名额。四个时间必须是 "
                    + "报名开始 < 报名截止 <= 活动开始 < 活动结束。")
    @SecurityRequirement(name = "bearerAuth")
    @PostMapping("/activity")
    public Result<ActivityVO> create(@Valid @RequestBody ActivityCreateDTO dto) {
        return Result.ok(activityService.create(dto));
    }

    @Operation(summary = "编辑活动",
            description = "仅组织者本人。只能改标题、说明、封面、公告；四个时间发布后不可改。"
                    + "活动已开始返回 409。")
    @SecurityRequirement(name = "bearerAuth")
    @PutMapping("/activity/{id}")
    public Result<ActivityVO> update(@PathVariable Long id,
                                     @Valid @RequestBody ActivityUpdateDTO dto) {
        return Result.ok(activityService.update(id, dto));
    }

    @Operation(summary = "下架活动",
            description = "仅组织者本人。下架后列表与详情不再返回，已有报名保留；重复下架幂等成功。")
    @SecurityRequirement(name = "bearerAuth")
    @PutMapping("/activity/{id}/offline")
    public Result<Void> offline(@PathVariable Long id) {
        activityService.offline(id);
        return Result.ok();
    }

    @Operation(summary = "活动列表",
            description = "公开，不需要登录。只返回已发布且未结束的活动，按开始时间升序。")
    // 公开接口刻意不写 @SecurityRequirement：Knife4j 只给声明了安全要求的接口挂 Authorization 头
    @GetMapping("/activity")
    public Result<PageVO<ActivityVO>> list(@RequestParam(defaultValue = "1") long page,
                                           @RequestParam(defaultValue = "10") long size) {
        return Result.ok(activityService.list(page, size));
    }

    @Operation(summary = "活动详情",
            description = "公开。已下架或不存在返回 404；已结束的活动仍可查看。")
    @GetMapping("/activity/{id}")
    public Result<ActivityVO> detail(@PathVariable Long id) {
        return Result.ok(activityService.detail(id));
    }

    @Operation(summary = "我创建的活动",
            description = "仅组织者。返回自己创建的全部活动，含已下架与已结束，按创建时间倒序。")
    @SecurityRequirement(name = "bearerAuth")
    // 路径落在 /api/user 下而不是 /api/activity/mine，原因见类注释
    @GetMapping("/user/activities")
    public Result<PageVO<ActivityVO>> myActivities(@RequestParam(defaultValue = "1") long page,
                                                   @RequestParam(defaultValue = "10") long size) {
        return Result.ok(activityService.myActivities(page, size));
    }
}
