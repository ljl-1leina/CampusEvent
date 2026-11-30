package com.campusevent.common.result;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 统一返回结构。code 与 HTTP 状态码同值，0 表示成功。
 */
@Schema(description = "统一返回结构")
@Getter
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class Result<T> {

    @Schema(description = "0 表示成功；其余与 HTTP 状态码同值", example = "0")
    private final int code;

    @Schema(description = "成功为 ok，失败为具体提示", example = "ok")
    private final String message;

    @Schema(description = "业务数据，失败时为 null")
    private final T data;

    public static <T> Result<T> ok(T data) {
        return new Result<>(0, "ok", data);
    }

    public static Result<Void> ok() {
        return new Result<>(0, "ok", null);
    }

    public static <T> Result<T> error(int code, String message) {
        return new Result<>(code, message, null);
    }
}
