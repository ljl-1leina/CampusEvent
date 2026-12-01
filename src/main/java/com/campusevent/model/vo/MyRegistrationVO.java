package com.campusevent.model.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 我的报名。活动信息内嵌，已下架的活动照常返回，由 activity.status 体现。
 * 取消报名会删除记录，所以这里的每一条都是当前有效的报名。
 */
@Schema(description = "我的报名项")
@Data
public class MyRegistrationVO {

    @Schema(description = "报名记录 id", example = "1")
    private Long id;

    @Schema(description = "报名时间")
    private LocalDateTime createdAt;

    @Schema(description = "真实姓名", example = "李明")
    private String realName;

    @Schema(description = "学号", example = "2023010101")
    private String studentNo;

    @Schema(description = "备注")
    private String remark;

    @Schema(description = "所属活动")
    private ActivityVO activity;
}
