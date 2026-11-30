package com.campusevent.interceptor;

import com.campusevent.common.constant.Constants;
import com.campusevent.common.context.LoginUser;
import com.campusevent.common.context.UserContext;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.time.Duration;

/**
 * 刷新 token 的拦截器，对 /api/** 全部生效，包括公开接口。
 * <p>
 * 为什么公开接口也要走：用户可能长时间只浏览活动列表，如果只在受保护接口续期，
 * 等他真正要报名时 token 已经过期。文档要求「每次访问刷新」，这里才落到实处。
 * <p>
 * 职责只有三件事：解析、续期、写 UserContext。任一环不成立都静默放行，
 * 由 LoginRequiredInterceptor 决定是否拒绝。
 */
@Component
@RequiredArgsConstructor
public class TokenRefreshInterceptor implements HandlerInterceptor {

    private final StringRedisTemplate stringRedisTemplate;

    @Override
    public boolean preHandle(@NonNull HttpServletRequest request,
                             @NonNull HttpServletResponse response,
                             @NonNull Object handler) {
        String token = resolveToken(request);
        if (token == null) {
            return true;
        }

        String key = Constants.LOGIN_TOKEN_PREFIX + token;
        LoginUser loginUser = LoginUser.fromRedisValue(
                stringRedisTemplate.opsForValue().get(key), token);
        if (loginUser == null) {
            return true;
        }

        // 滑动续期：只改过期时间，不重写 value
        stringRedisTemplate.expire(key, Duration.ofMinutes(Constants.TOKEN_TTL_MINUTES));
        UserContext.set(loginUser);
        return true;
    }

    @Override
    public void afterCompletion(@NonNull HttpServletRequest request,
                                @NonNull HttpServletResponse response,
                                @NonNull Object handler,
                                Exception ex) {
        // 只在这里清理：UserContext 只由本拦截器写入，而本拦截器对所有 /api/** 生效，
        // 清理放在这里才能覆盖被鉴权拦截器排除的注册、登录等路径。
        UserContext.clear();
    }

    private String resolveToken(HttpServletRequest request) {
        String header = request.getHeader(Constants.AUTH_HEADER);
        if (header == null || !header.startsWith(Constants.BEARER_PREFIX)) {
            return null;
        }
        String token = header.substring(Constants.BEARER_PREFIX.length()).trim();
        return token.isEmpty() ? null : token;
    }
}
