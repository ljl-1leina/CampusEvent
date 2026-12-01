package com.campusevent.model.vo;

import com.campusevent.model.entity.Registration;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 报名名单中的一条记录，仅组织者可见。
 */
@Schema(description = "报名名单项")
@Data
public class RegistrationVO {

    @Schema(description = "报名记录 id", example = "1")
    private Long id;

    @Schema(description = "真实姓名", example = "李明")
    private String realName;

    @Schema(description = "学号", example = "2023010101")
    private String studentNo;

    @Schema(description = "手机号，报名时取自账号", example = "13900001111")
    private String phone;

    @Schema(description = "备注", example = "需要素食")
    private String remark;

    @Schema(description = "报名时间")
    private LocalDateTime createdAt;

    public static RegistrationVO from(Registration registration) {
        RegistrationVO vo = new RegistrationVO();
        vo.setId(registration.getId());
        vo.setRealName(registration.getRealName());
        vo.setStudentNo(registration.getStudentNo());
        vo.setPhone(registration.getPhone());
        vo.setRemark(registration.getRemark());
        vo.setCreatedAt(registration.getCreatedAt());
        return vo;
    }
}
