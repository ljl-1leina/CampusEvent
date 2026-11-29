package com.campusevent.common.enums;

import lombok.Getter;

/**
 * 报名状态。与 tb_registration.status 对应。一人一活动仅一条记录，取消后重报复用。
 */
@Getter
public enum RegistrationStatus {

    REGISTERED(0, "已报名"),
    CANCELLED(1, "已取消");

    private final int code;

    private final String desc;

    RegistrationStatus(int code, String desc) {
        this.code = code;
        this.desc = desc;
    }
}
