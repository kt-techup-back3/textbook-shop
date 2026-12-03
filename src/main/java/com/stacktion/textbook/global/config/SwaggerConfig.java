package com.stacktion.textbook.global.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Swagger UI: 서버 실행 후 http://localhost:8080/swagger-ui.html
 * 오른쪽 위 Authorize 버튼에 로그인 토큰(JWT)을 넣으면 인증이 필요한 API도 시험할 수 있어요.
 */
@Configuration
public class SwaggerConfig {

    private static final String JWT = "JWT";

    @Bean
    public OpenAPI openAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("교재 판매 서비스 API")
                        .description("KT cloud TECH UP 3조 STACKTION - 수강생용 교재 판매 서비스 백엔드 API")
                        .version("v1"))
                .addSecurityItem(new SecurityRequirement().addList(JWT))
                .components(new Components().addSecuritySchemes(JWT,
                        new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")));
    }
}
