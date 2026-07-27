package com.iris.framework.common.enums;

public enum CommonErrorCode implements BaseErrorCode {
    SUCCESS(0, "success"),
    PARAM_INVALID(40001, "参数校验失败"),
    PARAM_MISSING(40002, "缺少必要参数"),
    UNAUTHORIZED(40101, "未登录"),
    TOKEN_INVALID(40102, "token 无效或已过期"),
    FORBIDDEN(40301, "无权限访问"),
    NOT_FOUND(40401, "资源不存在"),
    BUSINESS_ERROR(60001, "业务异常"),
    SYSTEM_ERROR(50001, "系统异常，请稍后重试"),
    /** Feign 超时/熔断降级 */
    REMOTE_UNAVAILABLE(50301, "远程服务超时或不可用");

    private final int code;
    private final String message;

    CommonErrorCode(int code, String message) {
        this.code = code;
        this.message = message;
    }

    @Override
    public int getCode() {
        return code;
    }

    @Override
    public String getMessage() {
        return message;
    }
}