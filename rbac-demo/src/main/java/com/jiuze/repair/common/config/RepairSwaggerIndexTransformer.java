package com.jiuze.repair.common.config;

import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.springdoc.core.properties.SwaggerUiConfigProperties;
import org.springdoc.core.properties.SwaggerUiOAuthProperties;
import org.springdoc.core.providers.ObjectMapperProvider;
import org.springdoc.webmvc.ui.SwaggerIndexPageTransformer;
import org.springdoc.webmvc.ui.SwaggerWelcomeCommon;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.resource.ResourceTransformerChain;
import org.springframework.web.servlet.resource.TransformedResource;

@Component
@ConditionalOnProperty(
        name = {"springdoc.swagger-ui.enabled", "springdoc.api-docs.enabled"},
        matchIfMissing = true)
public class RepairSwaggerIndexTransformer extends SwaggerIndexPageTransformer {
    private static final String INITIALIZER = "SwaggerUIBundle({";
    private final String authScript;

    public RepairSwaggerIndexTransformer(
            SwaggerUiConfigProperties config,
            SwaggerUiOAuthProperties oauth,
            SwaggerWelcomeCommon welcome,
            ObjectMapperProvider objectMapper)
            throws IOException {
        super(config, oauth, welcome, objectMapper);
        authScript =
                new ClassPathResource("swagger/swagger-auth.js")
                        .getContentAsString(StandardCharsets.UTF_8);
    }

    @Override
    public Resource transform(
            HttpServletRequest request, Resource resource, ResourceTransformerChain chain)
            throws IOException {
        Resource transformed = super.transform(request, resource, chain);
        if (!"swagger-initializer.js".equals(resource.getFilename())) return transformed;
        String script = transformed.getContentAsString(StandardCharsets.UTF_8);
        if (!script.contains(INITIALIZER)) {
            throw new IOException("Swagger UI 初始化格式已变更，请检查认证拦截器兼容性");
        }
        String result =
                authScript
                        + "\n"
                        + script.replace(
                                INITIALIZER,
                                INITIALIZER
                                        + "\n    requestInterceptor: repairSwaggerRequestInterceptor,");
        return new TransformedResource(transformed, result.getBytes(StandardCharsets.UTF_8));
    }
}
