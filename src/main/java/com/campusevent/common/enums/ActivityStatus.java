package com.campusevent.common.enums;

import lombok.Getter;

/**
 * 活动状态。与 tb_activity.status 对应。
 * 「已结束」不落状态，用 end_time 判断。
 */
@Getter
public enum ActivityStatus {

    PUBLISHED(0, "已发布"),
    OFFLINE(1, "已下架");

    private final int code;

    private final String desc;

    ActivityStatus(int code, String desc) {
        this.code = code;
        this.desc = desc;
    }

    public boolean matches(Integer code) {
        return code != null && code == this.code;
    }
}
