package com.campusevent.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * OpenAPI 文档配置，由 Knife4j 渲染。
 * 文档只在 dev 开放，prod 通过 knife4j.production 关闭。
 * <p>
 * 两个必须注意的点，都踩过：
 * <p>
 * 1. 安全方案用 apiKey 而不是 http/bearer。Knife4j 解析非 OAuth2 方案时，
 *    若方案没有 name 字段，会把 header 名兜底成方案 key（bearerAuth），
 *    导致 Authorize 填入的 token 被塞进 bearerAuth 头，Authorization 头始终为空。
 *    用 apiKey + name=Authorization 才能让 Authorize 真正生效。
 * <p>
 * 2. 需要登录的接口各自加 {@code @SecurityRequirement(name = "bearerAuth")}，
 *    不依赖根级全局 security —— Knife4j 只对声明了 security 的接口附加请求头。
 */
@Configuration
public class OpenApiConfig {

    private static final String SECURITY_SCHEME_NAME = "bearerAuth";

    @Bean
    public OpenAPI campusEventOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("CampusEvent 接口文档")
                        .version("v0.1")
                        .description("""
                                校园活动报名平台 MVP。

                                调用受保护接口的步骤：
                                1. 调「登录」拿到 token
                                2. 点右上角 Authorize，填入 Bearer <token>（Bearer 后有一个空格）
                                3. 之后带锁的接口会自动携带该头，不需要逐个手填

                                注意 Bearer 前缀不能省，服务端只认 Authorization: Bearer xxx。
                                """))
                .components(new Components()
                        .addSecuritySchemes(SECURITY_SCHEME_NAME, new SecurityScheme()
                                .type(SecurityScheme.Type.APIKEY)
                                .in(SecurityScheme.In.HEADER)
                                .name("Authorization")
                                .description("填 Bearer <token>，例如 Bearer 3f2678ed88d946f583d9515fb5f164f0")));
    }
}
