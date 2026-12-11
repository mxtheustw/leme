package br.com.leme.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.ZoneId;

@Configuration
public class TimeConfig {

    /** Fuso usado para decidir o que é "hoje" (mesmo do frontend). */
    public static final ZoneId ZONE = ZoneId.of("America/Sao_Paulo");

    /** Injetar o relógio permite testar código que depende da data atual. */
    @Bean
    Clock clock() {
        return Clock.system(ZONE);
    }
}
