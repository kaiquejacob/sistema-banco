package br.com.sistemabanco.infrastructure.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

@Configuration(proxyBeanMethods = false)
public class RelogioBancarioConfig {
    @Bean
    Clock relogioBancario() {
        return Clock.systemUTC();
    }
}
