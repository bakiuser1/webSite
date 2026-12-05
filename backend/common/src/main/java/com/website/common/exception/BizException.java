package com.website.common.exception;

import com.website.common.result.ResultCode;

/**
 * 业务异常：携带业务错误码，由各模块的全局异常处理器统一转成 Result 返回。
 */
public class BizException extends RuntimeException {

    private final int code;

    public BizException(ResultCode resultCode) {
        super(resultCode.getMessage());
        this.code = resultCode.getCode();
    }

    public BizException(int code, String message) {
        super(message);
        this.code = code;
    }

    public int getCode() {
        return code;
    }
}
