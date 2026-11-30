package com.campusevent.model.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;

/**
 * 登录成功返回。含基础信息，省掉登录后立即调 /api/user/me。
 */
@Schema(description = "登录成功返回")
@Data
@AllArgsConstructor
public class LoginVO {

    @Schema(description = "登录凭证，放入请求头 Authorization: Bearer {token}",
            example = "3f2678ed88d946f583d9515fb5f164f0")
    private String token;

    @Schema(description = "用户 id", example = "3")
    private Long userId;

    @Schema(description = "昵称", example = "用户1111")
    private String nickname;

    @Schema(description = "角色：0 用户 / 1 组织者", example = "0")
    private Integer role;
}
