package com.shoparmas.gta.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.reactive.function.client.WebClient;

@Configuration
public class WebClientConfig {
    @Bean
    //webclient sirve para hacer peticiones http a otras apis
    public WebClient.Builder webClientBuilder() {
        return WebClient.builder(); //devuelve un constructor para personalizar
    }
}
