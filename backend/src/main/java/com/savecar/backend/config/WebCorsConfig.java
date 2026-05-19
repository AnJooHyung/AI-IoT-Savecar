package com.savecar.backend.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
/**
 * 로컬 개발 환경에서 frontend와 backend 간 HTTP 호출을 허용하는 CORS 설정이다.
 *
 * <p>scenario-control과 dashboard가 각각 다른 dev server 포트에서 뜨기 때문에
 * /api 하위 경로에 대해 localhost 기반 origin을 열어 둔다.</p>
 */
public class WebCorsConfig implements WebMvcConfigurer {

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/api/**")
                .allowedOriginPatterns(
                        "http://localhost:3000",
                        "http://127.0.0.1:3000",
                        "http://localhost:5173",
                        "http://127.0.0.1:5173",
                        "http://localhost:5174",
                        "http://127.0.0.1:5174"
                )
                .allowedMethods("GET", "POST", "OPTIONS")
                .allowedHeaders("*");
    }
}
