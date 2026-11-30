package com.campusevent.controller;

import com.campusevent.common.result.Result;
import com.campusevent.model.dto.UserLoginDTO;
import com.campusevent.model.dto.UserRegisterDTO;
import com.campusevent.model.vo.LoginVO;
import com.campusevent.model.vo.UserInfoVO;
import com.campusevent.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "账号", description = "注册、登录、登出、我的信息")
@RestController
@RequestMapping("/api/user")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    @Operation(summary = "注册",
            description = "手机号 + 密码注册，昵称可选。手机号重复返回 409「手机号已注册」。")
    @PostMapping("/register")
    public Result<UserInfoVO> register(@Valid @RequestBody UserRegisterDTO dto) {
        return Result.ok(userService.register(dto));
    }

    @Operation(summary = "登录",
            description = "成功返回 token，用于后续接口的 Authorization 头。手机号不存在与密码错误返回同一提示 400。")
    @PostMapping("/login")
    public Result<LoginVO> login(@Valid @RequestBody UserLoginDTO dto) {
        return Result.ok(userService.login(dto));
    }

    @Operation(summary = "登出", description = "删除 Redis 中的 token，立即失效。token 已失效时返回 401。")
    @SecurityRequirement(name = "bearerAuth")
    @PostMapping("/logout")
    public Result<Void> logout() {
        userService.logout();
        return Result.ok();
    }

    @Operation(summary = "我的信息", description = "返回当前登录用户的 id、手机号、昵称、角色。")
    @SecurityRequirement(name = "bearerAuth")
    @GetMapping("/me")
    public Result<UserInfoVO> me() {
        return Result.ok(userService.me());
    }
}
