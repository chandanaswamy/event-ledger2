package com.ledger.gateway.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestTemplate;

@Configuration
public class RestTemplateConfig {

    @Bean
    public RestTemplate restTemplate() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        // 3 second connect timeout
        factory.setConnectTimeout(3000);
        // 5 second read timeout
        factory.setReadTimeout(5000);
        return new RestTemplate(factory);
    }
}