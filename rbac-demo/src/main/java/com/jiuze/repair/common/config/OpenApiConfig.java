package com.jiuze.repair.common.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import java.util.List;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {
    @Bean
    OpenAPI repairOpenApi() {
        return new OpenAPI()
                .info(
                        new Info()
                                .title("维修系统 RBAC 学习 Demo")
                                .version("v1")
                                .description(
                                        "调试步骤：先执行 POST /api/v1/auth/login，再将返回的 accessToken 填入右上角 Authorize（无需 Bearer 前缀），然后调用业务接口。"
                                                + "登录、刷新、退出会自动获取并携带 CSRF 令牌。首次登录如需改密，请执行 change-password 后重新登录。"
                                                + "刷新后需用新的 accessToken 更新 Authorize；退出后请清除授权。此 Demo 使用维修系统已有的本地密码账户。"))
                .components(
                        new Components()
                                .addSecuritySchemes(
                                        "bearerAuth",
                                        new SecurityScheme()
                                                .type(SecurityScheme.Type.HTTP)
                                                .scheme("bearer")
                                                .bearerFormat("JWT")
                                                .description(
                                                        "填写登录或刷新接口返回的 accessToken，不要填写 refresh Cookie 或 Bearer 前缀。")))
                .addSecurityItem(new SecurityRequirement().addList("bearerAuth"));
    }

    @Bean
    OpenApiCustomizer publicAuthOperations() {
        return api -> {
            if (api.getPaths() == null) return;
            for (String action : List.of("csrf", "login", "refresh", "logout")) {
                var path = api.getPaths().get("/api/v1/auth/" + action);
                if (path != null)
                    path.readOperations().forEach(operation -> operation.setSecurity(List.of()));
            }
        };
    }
}
