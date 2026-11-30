package com.campusevent.common.context;

/**
 * 当前登录用户。token 一并存下来，登出时需要，避免 Service 接收 token 参数。
 */
public record LoginUser(Long userId, Integer role, String token) {

    private static final String SEPARATOR = ":";

    /**
     * 序列化为 Redis 中 login:token:{token} 的值，形如 3:0。
     * role 一并缓存在这里，避免每个请求回表查一次。
     */
    public String toRedisValue() {
        return userId + SEPARATOR + role;
    }

    /**
     * 从 Redis 值还原。格式不对返回 null，由调用方按未登录处理。
     */
    public static LoginUser fromRedisValue(String value, String token) {
        if (value == null) {
            return null;
        }
        String[] parts = value.split(SEPARATOR);
        if (parts.length != 2) {
            return null;
        }
        try {
            return new LoginUser(Long.valueOf(parts[0]), Integer.valueOf(parts[1]), token);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
