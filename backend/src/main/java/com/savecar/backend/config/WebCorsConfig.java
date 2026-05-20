package com.savecar.backend.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
/**
 * Local and shared-dev CORS settings for frontend access to backend APIs.
 *
 * <p>The savecar frontend can run from local ports or from the shared host IP
 * `100.86.18.56`, so the backend accepts both localhost-based and shared-host
 * origins for `/api/**` routes.</p>
 */
public class WebCorsConfig implements WebMvcConfigurer {

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/api/**")
                .allowedOriginPatterns(
                        "http://localhost:3000",
                        "http://127.0.0.1:3000",
                        "http://100.86.18.56:3000",
                        "http://localhost:5173",
                        "http://127.0.0.1:5173",
                        "http://100.86.18.56:5173",
                        "http://localhost:5174",
                        "http://127.0.0.1:5174",
                        "http://100.86.18.56:5174"
                )
                .allowedMethods("GET", "POST", "OPTIONS")
                .allowedHeaders("*");
    }
}
