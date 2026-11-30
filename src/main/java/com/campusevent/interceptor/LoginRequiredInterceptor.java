package com.campusevent.interceptor;

import com.campusevent.common.context.UserContext;
import com.campusevent.common.exception.BizException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpMethod;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.regex.Pattern;

/**
 * 登录校验拦截器。只判断「有没有登录」，不查库、不查 Redis——
 * token 解析与续期已经在 TokenRefreshInterceptor 里做完了。
 * 角色与资源归属判断放在 Service。
 * <p>
 * 必须在 TokenRefreshInterceptor 之后注册，否则 UserContext 永远是空的。
 */
@Component
public class LoginRequiredInterceptor implements HandlerInterceptor {

    /** 活动详情：/api/activity/{数字 id}。用数字限定，避免把 /api/activity/mine 也放行 */
    private static final Pattern ACTIVITY_DETAIL = Pattern.compile("^/api/activity/\\d+$");

    private static final String ACTIVITY_LIST = "/api/activity";

    @Override
    public boolean preHandle(@NonNull HttpServletRequest request,
                             @NonNull HttpServletResponse response,
                             @NonNull Object handler) {
        if (isPublicRead(request)) {
            return true;
        }
        if (!UserContext.isPresent()) {
            throw new BizException(401, "请先登录");
        }
        return true;
    }

    /**
     * 公开读接口：活动列表与详情，不需要登录。
     * 这里按方法 + 路径判断，因为 excludePathPatterns 无法区分请求方法，
     * 而 POST /api/activity（创建）必须校验登录。
     */
    private boolean isPublicRead(HttpServletRequest request) {
        if (!HttpMethod.GET.matches(request.getMethod())) {
            return false;
        }
        String uri = request.getRequestURI();
        return ACTIVITY_LIST.equals(uri) || ACTIVITY_DETAIL.matcher(uri).matches();
    }
}
