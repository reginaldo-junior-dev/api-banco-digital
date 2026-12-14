package br.com.nexobank.api.shared.util;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class CpfValidatorTest {

	@ParameterizedTest
	@ValueSource(strings = { "52998224725", "529.982.247-25", "11144477735" })
	void aceitaCpfValidoComOuSemMascara(String cpf) {
		assertThat(CpfValidator.valido(cpf)).isTrue();
	}

	@ParameterizedTest
	@ValueSource(strings = { "52998224724", "12345678900", "11111111111", "529.982.24725", "5299822472", "abc" })
	void rejeitaCpfInvalido(String cpf) {
		assertThat(CpfValidator.valido(cpf)).isFalse();
	}

	@ParameterizedTest
	@ValueSource(strings = { "529.982.247-25" })
	void normalizaParaSoDigitos(String cpf) {
		assertThat(CpfValidator.normalizar(cpf)).isEqualTo("52998224725");
	}

}
