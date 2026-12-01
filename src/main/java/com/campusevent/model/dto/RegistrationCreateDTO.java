package com.campusevent.model.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 报名入参。手机号不从入参接收，由后端取登录账号的 phone。
 */
@Schema(description = "报名入参")
@Data
public class RegistrationCreateDTO {

    @Schema(description = "真实姓名，2-20 字", example = "李明")
    @NotBlank(message = "真实姓名不能为空")
    @Size(min = 2, max = 20, message = "真实姓名需为 2-20 个字符")
    private String realName;

    @Schema(description = "学号，4-20 位字母或数字", example = "2023010101")
    @NotBlank(message = "学号不能为空")
    @Pattern(regexp = "^[0-9A-Za-z]{4,20}$", message = "学号需为 4-20 位字母或数字")
    private String studentNo;

    @Schema(description = "备注，最多 200 字", example = "需要素食")
    @Size(max = 200, message = "备注最多 200 个字符")
    private String remark;
}
