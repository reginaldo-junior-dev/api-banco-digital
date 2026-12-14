package br.com.nexobank.api.categorizacao.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.function.Consumer;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.ai.chat.client.ChatClient;

import br.com.nexobank.api.categorizacao.service.CategorizadorTransacao.Resultado;
import br.com.nexobank.api.transacao.model.Categoria;
import br.com.nexobank.api.transacao.model.CategoriaOrigem;

/** Teste unitário com ChatClient mockado: nenhuma chamada vai para a Anthropic. */
class CategorizadorIaTest {

	private final ChatClient chatClient = mock(ChatClient.class, RETURNS_DEEP_STUBS);
	private final CategorizadorIa categorizador =
			new CategorizadorIa(chatClient, new CategorizadorPorRegra(), Duration.ofMillis(500));

	@ParameterizedTest
	@CsvSource({
			"ALIMENTACAO, ALIMENTACAO",
			"'  transporte\n', TRANSPORTE",
			"Alimentação., ALIMENTACAO",
			"Transferência pessoal, TRANSFERENCIA_PESSOAL"
	})
	void respostaValidaViraCategoriaComOrigemIa(String resposta, Categoria esperada) {
		responder(resposta);

		assertThat(categorizador.categorizar("Almoço no restaurante", new BigDecimal("50.00")))
				.isEqualTo(new Resultado(esperada, CategoriaOrigem.IA));
	}

	@ParameterizedTest
	@CsvSource({ "PIZZA", "A categoria é ALIMENTACAO", "RECEITA", "SAQUE", "''" })
	void respostaInvalidaViraOutrosComOrigemIa(String resposta) {
		responder(resposta);

		assertThat(categorizador.categorizar("Almoço no restaurante", new BigDecimal("50.00")))
				.isEqualTo(new Resultado(Categoria.OUTROS, CategoriaOrigem.IA));
	}

	@Test
	void erroNaIaCaiNaCategorizacaoPorRegra() {
		when(chatClient.prompt().user(any(Consumer.class)).call().content())
				.thenThrow(new RuntimeException("API indisponível"));

		assertThat(categorizador.categorizar("Almoço no restaurante", new BigDecimal("50.00")))
				.isEqualTo(new Resultado(Categoria.ALIMENTACAO, CategoriaOrigem.REGRA));
	}

	@Test
	void demoraAcimaDoTimeoutCaiNaCategorizacaoPorRegra() {
		when(chatClient.prompt().user(any(Consumer.class)).call().content()).thenAnswer(invocacao -> {
			Thread.sleep(5_000);
			return "LAZER";
		});

		long inicio = System.nanoTime();
		Resultado resultado = categorizador.categorizar("Uber pro aeroporto", new BigDecimal("80.00"));

		assertThat(resultado).isEqualTo(new Resultado(Categoria.TRANSPORTE, CategoriaOrigem.REGRA));
		assertThat(Duration.ofNanos(System.nanoTime() - inicio)).isLessThan(Duration.ofSeconds(3));
	}

	@SuppressWarnings("unchecked")
	private void responder(String resposta) {
		when(chatClient.prompt().user(any(Consumer.class)).call().content()).thenReturn(resposta);
	}

}
