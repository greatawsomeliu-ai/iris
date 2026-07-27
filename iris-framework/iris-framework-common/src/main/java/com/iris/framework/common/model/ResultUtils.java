package com.iris.framework.common.model;

import com.iris.framework.common.exception.BizException;

public final class ResultUtils {
    private ResultUtils() {
    }

    public static <T> T unwrap(Result<T> result) {
        if (result == null) {
            throw new BizException("服务响应为空");
        }
        if (result.getCode() != 0) {
            throw new BizException(result.getMessage());
        }
        return result.getData();
    }
}
