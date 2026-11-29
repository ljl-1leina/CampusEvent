package com.campusevent.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 报名记录。一人一活动仅一条，取消后重新报名复用同一条记录。
 */
@Data
@TableName("tb_registration")
public class Registration {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long activityId;

    private Long userId;

    private String realName;

    private String studentNo;

    /** 报名手机号，报名时取自账号，不接受客户端传入 */
    private String phone;

    private String remark;

    /** 0 已报名 / 1 已取消，取值见 RegistrationStatus */
    private Integer status;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
