package com.campusevent.model.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;

@Schema(description = "用户信息")
@Data
@AllArgsConstructor
public class UserInfoVO {

    @Schema(description = "用户 id", example = "3")
    private Long id;

    @Schema(description = "手机号", example = "13900001111")
    private String phone;

    @Schema(description = "昵称", example = "用户1111")
    private String nickname;

    @Schema(description = "角色：0 用户 / 1 组织者", example = "0")
    private Integer role;
}
