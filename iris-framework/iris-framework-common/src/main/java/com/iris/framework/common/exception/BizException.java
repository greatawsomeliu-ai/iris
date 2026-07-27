package com.iris.framework.common.exception;

import com.iris.framework.common.enums.BaseErrorCode;
import com.iris.framework.common.enums.CommonErrorCode;

public class BizException extends RuntimeException {
    private final int code;

    public BizException(String message) {
        super(message);
        this.code = CommonErrorCode.BUSINESS_ERROR.getCode();
    }

    public BizException(BaseErrorCode errorCode) {
        super(errorCode.getMessage());
        this.code = errorCode.getCode();
    }

    public BizException(BaseErrorCode errorCode, String message) {
        super(message);
        this.code = errorCode.getCode();
    }

    public BizException(int code, String message) {
        super(message);
        this.code = code;
    }

    public int getCode() {
        return code;
    }
}
