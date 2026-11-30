package com.campusevent.config;

import com.campusevent.interceptor.LoginRequiredInterceptor;
import com.campusevent.interceptor.TokenRefreshInterceptor;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
@RequiredArgsConstructor
public class WebMvcConfig implements WebMvcConfigurer {

    private final TokenRefreshInterceptor tokenRefreshInterceptor;

    private final LoginRequiredInterceptor loginRequiredInterceptor;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        // 顺序不能反：刷新拦截器解析 token 并写入 UserContext，鉴权拦截器依赖这个结果
        registry.addInterceptor(tokenRefreshInterceptor)
                .addPathPatterns("/api/**")
                .order(1);

        registry.addInterceptor(loginRequiredInterceptor)
                .addPathPatterns("/api/**")
                // 注册与登录不校验 token；活动列表与详情按请求方法放行，见 LoginRequiredInterceptor
                .excludePathPatterns("/api/user/register", "/api/user/login")
                .order(2);
    }

    /**
     * 只放行 Knife4j 文档页所需的两个路径。
     * 默认静态映射是关掉的（application.yml 中 add-mappings=false），
     * 否则 /api/xxx 这类不存在的路径也会匹配到 /** 资源 handler，
     * 拦截器随之执行并返回 401，而不是预期的 404。
     */
    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.addResourceHandler("/doc.html")
                .addResourceLocations("classpath:/META-INF/resources/");
        registry.addResourceHandler("/webjars/**")
                .addResourceLocations("classpath:/META-INF/resources/webjars/");
    }
}
