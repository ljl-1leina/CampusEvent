package com.campusevent.controller;

import com.campusevent.common.result.Result;
import com.campusevent.model.dto.RegistrationCreateDTO;
import com.campusevent.model.vo.MyRegistrationVO;
import com.campusevent.model.vo.PageVO;
import com.campusevent.model.vo.RegistrationVO;
import com.campusevent.service.RegistrationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 报名接口。
 * <p>
 * 报名与取消都挂在具体活动下（/api/activity/{id}/register），因为报名天然属于某个活动；
 * 「我的报名」挂在 /api/user 下，是站在当前用户视角的查询。
 * <p>
 * 这些路径都在登录拦截器覆盖范围内，没有公开接口。
 */
@Tag(name = "报名", description = "报名、取消、我的报名、报名名单")
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class RegistrationController {

    private final RegistrationService registrationService;

    @Operation(summary = "报名",
            description = "需登录。请求体只填姓名、学号、备注，手机号由后端取登录账号。"
                    + "窗口外返回 400，重复报名返回 409。组织者可以报名自己的活动。")
    @SecurityRequirement(name = "bearerAuth")
    @PostMapping("/activity/{id}/register")
    public Result<Void> register(@PathVariable Long id,
                                 @Valid @RequestBody RegistrationCreateDTO dto) {
        registrationService.register(id, dto);
        return Result.ok();
    }

    @Operation(summary = "取消报名",
            description = "需登录。物理删除这条报名记录；从未报名过、或已经取消过，都返回 404「报名记录不存在」。"
                    + "MVP 不限制取消时间。")
    @SecurityRequirement(name = "bearerAuth")
    @DeleteMapping("/activity/{id}/register")
    public Result<Void> cancel(@PathVariable Long id) {
        registrationService.cancel(id);
        return Result.ok();
    }

    @Operation(summary = "我的报名",
            description = "需登录。按报名时间倒序，不分页。取消过的报名不会出现在这里。"
                    + "活动已下架时照常返回，由 activity.status 体现。")
    @SecurityRequirement(name = "bearerAuth")
    @GetMapping("/user/registrations")
    public Result<List<MyRegistrationVO>> myRegistrations() {
        return Result.ok(registrationService.myRegistrations());
    }

    @Operation(summary = "报名名单",
            description = "仅活动组织者本人。按报名时间升序。取消过的用户不在名单中。")
    @SecurityRequirement(name = "bearerAuth")
    @GetMapping("/activity/{id}/registrations")
    public Result<PageVO<RegistrationVO>> registrations(@PathVariable Long id,
                                                        @RequestParam(defaultValue = "1") long page,
                                                        @RequestParam(defaultValue = "10") long size) {
        return Result.ok(registrationService.listByActivity(id, page, size));
    }
}
