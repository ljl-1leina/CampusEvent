package com.campusevent.common.constant;

/**
 * 全局常量。
 */
public final class Constants {

    private Constants() {
    }

    /** 登录态请求头 */
    public static final String AUTH_HEADER = "Authorization";

    /** 登录态请求头前缀，取值形如 "Bearer xxx" */
    public static final String BEARER_PREFIX = "Bearer ";

    /** token 在 Redis 中的 key 前缀，完整 key 为 login:token:{token} */
    public static final String LOGIN_TOKEN_PREFIX = "login:token:";

    /** token 有效期（分钟），每次访问刷新 */
    public static final long TOKEN_TTL_MINUTES = 30L;
}
