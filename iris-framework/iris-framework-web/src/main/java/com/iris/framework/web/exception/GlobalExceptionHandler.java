package com.iris.framework.web.exception;

import com.iris.framework.common.enums.CommonErrorCode;
import com.iris.framework.common.exception.BizException;
import com.iris.framework.common.model.Result;
import com.iris.framework.common.util.ErrorHttpStatuses;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.NoHandlerFoundException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(BizException.class)
    public ResponseEntity<Result<Void>> handleBizException(BizException ex, HttpServletRequest request) {
        log.warn("业务异常 {} {} code={} message={}",
                request.getMethod(), request.getRequestURI(), ex.getCode(), ex.getMessage());
        return build(ex.getCode(), ex.getMessage());
    }

    @ExceptionHandler({MethodArgumentNotValidException.class, BindException.class})
    public ResponseEntity<Result<Void>> handleParamException(Exception ex, HttpServletRequest request) {
        String message = CommonErrorCode.PARAM_INVALID.getMessage();
        if (ex instanceof MethodArgumentNotValidException manve) {
            FieldError fieldError = manve.getBindingResult().getFieldError();
            if (fieldError != null) {
                message = fieldError.getField() + " " + fieldError.getDefaultMessage();
            }
        } else if (ex instanceof BindException be) {
            FieldError fieldError = be.getBindingResult().getFieldError();
            if (fieldError != null) {
                message = fieldError.getField() + " " + fieldError.getDefaultMessage();
            }
        }
        log.warn("参数校验失败 {} {} message={}", request.getMethod(), request.getRequestURI(), message);
        return build(CommonErrorCode.PARAM_INVALID.getCode(), message);
    }

    @ExceptionHandler({
            MissingServletRequestParameterException.class,
            MethodArgumentTypeMismatchException.class,
            HttpMessageNotReadableException.class
    })
    public ResponseEntity<Result<Void>> handleBadRequest(Exception ex, HttpServletRequest request) {
        String message = ex instanceof HttpMessageNotReadableException
                ? "请求体格式错误"
                : (ex.getMessage() == null ? CommonErrorCode.PARAM_INVALID.getMessage() : ex.getMessage());
        log.warn("请求参数异常 {} {} message={}", request.getMethod(), request.getRequestURI(), message);
        return build(CommonErrorCode.PARAM_INVALID.getCode(), message);
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<Result<Void>> handleMethodNotSupported(HttpRequestMethodNotSupportedException ex,
                                                                 HttpServletRequest request) {
        String message = "不支持的请求方法: " + ex.getMethod();
        log.warn("方法不允许 {} {} message={}", request.getMethod(), request.getRequestURI(), message);
        return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED)
                .body(Result.fail(CommonErrorCode.PARAM_INVALID.getCode(), message));
    }

    @ExceptionHandler({NoHandlerFoundException.class, NoResourceFoundException.class})
    public ResponseEntity<Result<Void>> handleNotFound(Exception ex, HttpServletRequest request) {
        log.warn("资源不存在 {} {}", request.getMethod(), request.getRequestURI());
        return build(CommonErrorCode.NOT_FOUND.getCode(), CommonErrorCode.NOT_FOUND.getMessage());
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Result<Void>> handleException(Exception ex, HttpServletRequest request) {
        log.error("系统异常 {} {}", request.getMethod(), request.getRequestURI(), ex);
        return build(CommonErrorCode.SYSTEM_ERROR.getCode(), CommonErrorCode.SYSTEM_ERROR.getMessage());
    }

    private ResponseEntity<Result<Void>> build(int code, String message) {
        return ResponseEntity.status(ErrorHttpStatuses.resolve(code))
                .body(Result.fail(code, message));
    }
}
