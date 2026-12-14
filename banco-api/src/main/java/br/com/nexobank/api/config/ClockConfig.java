package br.com.nexobank.api.config;

import java.time.Clock;
import java.time.Duration;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ClockConfig {

	/**
	 * Relógio UTC com precisão de microssegundos, a mesma do timestamptz do Postgres:
	 * o horário devolvido numa resposta é igual ao que fica gravado no banco.
	 */
	@Bean
	public Clock clock() {
		return Clock.tick(Clock.systemUTC(), Duration.ofNanos(1_000));
	}

}
