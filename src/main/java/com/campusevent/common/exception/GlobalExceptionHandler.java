package com.campusevent.common.exception;

import com.campusevent.common.result.Result;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.ErrorResponse;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.NoHandlerFoundException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/**
 * 全局异常处理。HTTP 状态码与 Result.code 同值，靠 ResponseEntity 设置。
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(BizException.class)
    public ResponseEntity<Result<Void>> handleBizException(BizException e) {
        log.warn("业务拒绝: code={}, message={}", e.getCode(), e.getMessage());
        return build(e.getCode(), e.getMessage());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Result<Void>> handleMethodArgumentNotValid(MethodArgumentNotValidException e) {
        FieldError fieldError = e.getBindingResult().getFieldError();
        String message = fieldError == null ? "参数错误" : fieldError.getDefaultMessage();
        log.warn("参数校验失败: {}", message);
        return build(400, message);
    }

    /**
     * 路径变量类型不符、缺少必填参数、请求体无法解析，都归为参数错误。
     */
    @ExceptionHandler({
            MethodArgumentTypeMismatchException.class,
            MissingServletRequestParameterException.class,
            HttpMessageNotReadableException.class
    })
    public ResponseEntity<Result<Void>> handleBadRequest(Exception e) {
        log.warn("请求参数不合法: {}", e.getMessage());
        return build(400, "参数错误");
    }

    @ExceptionHandler({NoHandlerFoundException.class, NoResourceFoundException.class})
    public ResponseEntity<Result<Void>> handleNotFound(Exception e) {
        // NoHandlerFoundException：没有任何 handler 匹配
        // NoResourceFoundException：命中静态资源 handler 但文件不存在（静态映射若被开启才会走到）
        log.warn("资源不存在: {}", e.getMessage());
        return build(404, "资源不存在");
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Result<Void>> handleException(Exception e) {
        // Spring 标准 MVC 异常（405、406、415 等）自带建议状态码，4xx 直接采用。
        // 只接 4xx：ErrorResponse 也覆盖 ConversionNotSupportedException 这类 5xx 异常，
        // 那些必须走下面的 error 分支，否则会丢堆栈、把服务端故障说成客户端问题。
        if (e instanceof ErrorResponse errorResponse && errorResponse.getStatusCode().is4xxClientError()) {
            int code = errorResponse.getStatusCode().value();
            log.warn("请求被拒绝: code={}, type={}", code, e.getClass().getSimpleName());
            return build(code, "请求不合法");
        }
        log.error("系统异常", e);
        return build(500, "系统异常");
    }

    private ResponseEntity<Result<Void>> build(int code, String message) {
        return ResponseEntity.status(code).body(Result.error(code, message));
    }
}
