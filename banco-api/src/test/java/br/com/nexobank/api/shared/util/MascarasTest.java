package br.com.nexobank.api.shared.util;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class MascarasTest {

	@ParameterizedTest
	@CsvSource({
			"Reginaldo Junior Wagner Silva, Reginaldo J. W. S.",
			"Maria da Silva Souza, Maria S. S.",
			"João dos Santos e Oliveira, João S. O.",
			"Fulano Beltrano, Fulano B.",
			"Cher, Cher",
			"  ana   maria  lima , ana M. L."
	})
	void mascaraOTitular(String nome, String esperado) {
		assertThat(Mascaras.titular(nome)).isEqualTo(esperado);
	}

	@Test
	void mascaraODocumento() {
		assertThat(Mascaras.documento("12345678909")).isEqualTo("***.456.789-**");
	}

	@Test
	void mascaraAConta() {
		assertThat(Mascaras.conta("12345678")).isEqualTo("****5678");
	}

	@Test
	void formataMoedaNoPadraoBrasileiro() {
		assertThat(Moeda.formatar(new java.math.BigDecimal("50000.00"))).isEqualTo("R$ 50.000,00");
	}

}
