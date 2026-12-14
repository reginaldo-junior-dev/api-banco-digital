package br.com.nexobank.api;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/** Nos testes, o Clock injetado na aplicação é o RelogioDeTeste (que pode ser fixado). */
@TestConfiguration(proxyBeanMethods = false)
class RelogioTestConfiguration {

	@Bean
	@Primary
	RelogioDeTeste relogioDeTeste() {
		return new RelogioDeTeste();
	}

}
