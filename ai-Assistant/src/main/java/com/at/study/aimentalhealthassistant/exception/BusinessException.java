package com.at.study.aimentalhealthassistant.exception;

/**
 * 业务异常类
 */

import lombok.Getter;

@Getter
public class BusinessException extends RuntimeException {
    private final String code;
    private final String msg;
    private final Object data;

    public BusinessException(String message) {
        super(message);
        this.code = "BUSSINESS_ERROR";
        this.msg = message;
        this.data = null;
    }

    /** 携带错误码的业务异常（code 取 ResultCode.getCode()） */
    public BusinessException(String code, String message) {
        super(message);
        this.code = code;
        this.msg = message;
        this.data = null;
    }
}
