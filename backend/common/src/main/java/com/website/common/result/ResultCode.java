package com.website.common.result;

/**
 * 统一响应码。
 * 约定：0 表示成功；前三位为 HTTP 状态码语义，后两位为业务细分。
 */
public enum ResultCode {

    SUCCESS(0, "成功"),

    BAD_REQUEST(40000, "请求参数错误"),
    UNAUTHORIZED(40100, "未登录或登录已过期"),
    LOGIN_FAILED(40101, "用户名或密码错误"),
    PASSWORD_ERROR(40102, "原密码错误"),
    FORBIDDEN(40300, "无权限"),
    USER_NOT_FOUND(40401, "用户不存在"),
    RESOURCE_NOT_FOUND(40400, "资源不存在"),
    USER_EXISTS(40901, "用户名已存在"),
    LIMIT_EXCEEDED(41300, "超出限制"),

    SYSTEM_ERROR(50000, "系统繁忙，请稍后重试");

    private final int code;
    private final String message;

    ResultCode(int code, String message) {
        this.code = code;
        this.message = message;
    }

    public int getCode() {
        return code;
    }

    public String getMessage() {
        return message;
    }
}
