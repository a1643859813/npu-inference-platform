package com.example.demo.common;

/**
 * Standardized enterprise API error codes.
 */
public enum ErrorCode {

    BAD_REQUEST(400, "参数校验失败或请求不合法"),
    UNAUTHORIZED(401, "未登录或令牌已失效"),
    FORBIDDEN(403, "权限不足"),
    NOT_FOUND(404, "请求资源不存在"),
    CONFLICT(409, "幂等冲突或重复操作"),
    RATE_LIMITED(429, "请求过于频繁，请稍后再试"),
    INTERNAL_ERROR(500, "系统内部异常");

    private final int code;
    private final String defaultMessage;

    ErrorCode(int code, String defaultMessage) {
        this.code = code;
        this.defaultMessage = defaultMessage;
    }

    public int getCode() {
        return code;
    }

    public String getDefaultMessage() {
        return defaultMessage;
    }
}
