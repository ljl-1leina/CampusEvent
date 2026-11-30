package com.campusevent.model.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Schema(description = "登录入参")
@Data
public class UserLoginDTO {

    @Schema(description = "手机号", example = "13900001111")
    @NotBlank(message = "手机号不能为空")
    private String phone;

    @Schema(description = "密码", example = "123456")
    @NotBlank(message = "密码不能为空")
    @Size(max = 32, message = "密码长度不合法")
    private String password;
}
