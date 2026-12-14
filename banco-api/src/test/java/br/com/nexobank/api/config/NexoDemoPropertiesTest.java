package br.com.nexobank.api.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import jakarta.validation.Validation;
import jakarta.validation.Validator;

class NexoDemoPropertiesTest {

	private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

	@Test
	void habilitadoSemSenhaImpedeASubida() {
		assertThat(validator.validate(new NexoDemoProperties(true, null))).isNotEmpty();
		assertThat(validator.validate(new NexoDemoProperties(true, "  "))).isNotEmpty();
	}

	@Test
	void habilitadoComSenhaOuDesligadoEhValido() {
		assertThat(validator.validate(new NexoDemoProperties(true, "demo12345"))).isEmpty();
		assertThat(validator.validate(new NexoDemoProperties(false, null))).isEmpty();
	}

}
