package com.campusevent.model.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Schema(description = "注册入参")
@Data
public class UserRegisterDTO {

    @Schema(description = "手机号", example = "13900001111")
    @NotBlank(message = "手机号不能为空")
    @Pattern(regexp = "^1\\d{10}$", message = "手机号格式不正确")
    private String phone;

    @Schema(description = "密码，6-32 位", example = "123456")
    @NotBlank(message = "密码不能为空")
    @Size(min = 6, max = 32, message = "密码长度需为 6-32 位")
    private String password;

    /** 可选，不填则由后端生成「用户 + 手机号后四位」 */
    @Schema(description = "昵称，可不填；不填时自动生成「用户 + 手机号后四位」", example = "小林")
    @Size(max = 32, message = "昵称最多 32 个字符")
    private String nickname;
}
