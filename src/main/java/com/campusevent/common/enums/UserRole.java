package com.campusevent.common.enums;

import lombok.Getter;

/**
 * 用户角色。与 tb_user.role 对应。
 */
@Getter
public enum UserRole {

    USER(0, "用户"),
    ORGANIZER(1, "组织者");

    private final int code;

    private final String desc;

    UserRole(int code, String desc) {
        this.code = code;
        this.desc = desc;
    }
}
