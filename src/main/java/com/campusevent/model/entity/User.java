package com.campusevent.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 用户与组织者共用一张表，用 role 区分。
 */
@Data
@TableName("tb_user")
public class User {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 手机号，登录凭证 */
    private String phone;

    /** BCrypt 加密后的密码 */
    private String password;

    /** 昵称，仅展示，不唯一 */
    private String nickname;

    /** 0 用户 / 1 组织者，取值见 UserRole */
    private Integer role;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
