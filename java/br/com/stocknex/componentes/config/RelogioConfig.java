package br.com.stocknex.componentes.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

// Relógio do sistema. Fica como "bean" para os testes poderem usar uma data fixa.
@Configuration
public class RelogioConfig {
    @Bean
    public Clock relogio() {
        return Clock.systemDefaultZone();
    }
}