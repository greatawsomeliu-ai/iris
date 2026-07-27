package com.iris.api.feign.fallback;

import com.iris.framework.common.enums.CommonErrorCode;
import com.iris.framework.common.model.Result;
import lombok.extern.slf4j.Slf4j;

@Slf4j
public final class FeignFallbackSupport {
    private FeignFallbackSupport() {
    }

    public static <T> Result<T> fail(String client, String method, Throwable cause) {
        String reason = cause == null ? "unknown" : cause.toString();
        log.warn("feign fallback, client={}, method={}, cause={}", client, method, reason);
        return Result.fail(
                CommonErrorCode.REMOTE_UNAVAILABLE.getCode(),
                CommonErrorCode.REMOTE_UNAVAILABLE.getMessage() + ": " + client + "#" + method);
    }

    public static <T> Result<T> defaultData(String client, String method, T data, Throwable cause) {
        String reason = cause == null ? "unknown" : cause.toString();
        log.warn("feign fallback default-data, client={}, method={}, cause={}", client, method, reason);
        return Result.success(data);
    }
}