package com.campusevent.common.exception;

import lombok.Getter;

/**
 * 业务异常。code 直接作为 HTTP 状态码返回。
 */
@Getter
public class BizException extends RuntimeException {

    private final int code;

    public BizException(int code, String message) {
        super(message);
        this.code = code;
    }
}
