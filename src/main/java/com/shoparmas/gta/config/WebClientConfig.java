package com.shoparmas.gta.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebClientConfig {
    @Bean
    //webclient sirve para hacer peticiones http a otras apis
    public WebClient.Builder webClientBuilder() {
        return WebClient.builder(); //devuelve un constructor para personalizar
    }

    @Bean
    public WebMvcConfigurer corsConfigurer(
            @Value("${SHOPARMAS_CATALOG_CORS_ORIGINS:http://localhost:5173,http://127.0.0.1:5173}") String[] catalogOrigins) {
        return new WebMvcConfigurer() {
            @Override
            // configuracion para permitir que app externas consuman los endpoint sin que el navegador los bloquee por seguridad
            public void addCorsMappings(CorsRegistry registry) {
                registry.addMapping("/api/v1/catalogo/**")
                        .allowedOrigins(catalogOrigins)
                        .allowedMethods("GET", "POST", "PUT", "OPTIONS")
                        .allowedHeaders("*")
                        .allowCredentials(false);

                registry.addMapping("/**")
                        .allowedOriginPatterns("*")
                        .allowedMethods("GET", "POST", "PUT", "DELETE", "PATCH", "OPTIONS")
                        .allowedHeaders("*")            
                        .allowCredentials(false);   //desactiva soporte automatico de credecnciales 
            }
        };
    }
}
