package br.com.nexobank.api.categorizacao.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import br.com.nexobank.api.categorizacao.service.CategorizadorTransacao.Resultado;
import br.com.nexobank.api.transacao.model.Categoria;
import br.com.nexobank.api.transacao.model.CategoriaOrigem;

class CategorizadorPorRegraTest {

	private final CategorizadorPorRegra categorizador = new CategorizadorPorRegra();

	@ParameterizedTest
	@CsvSource({
			"Almoço no restaurante, ALIMENTACAO",
			"pedido IFOOD, ALIMENTACAO",
			"Mercado do mês, ALIMENTACAO",
			"Uber pro trabalho, TRANSPORTE",
			"gasolina, TRANSPORTE",
			"Aluguel dezembro, MORADIA",
			"conta de luz, CONTAS",
			"Internet fibra, CONTAS",
			"Farmácia, SAUDE",
			"Mensalidade da faculdade, EDUCACAO",
			"ingresso do show, LAZER",
			"Presente de aniversário, COMPRAS",
			"Mesada do filho, TRANSFERENCIA_PESSOAL"
	})
	void reconhecePalavrasChaveIgnorandoAcentoEMaiuscula(String descricao, Categoria esperada) {
		assertThat(categorizador.categorizar(descricao, BigDecimal.TEN))
				.isEqualTo(new Resultado(esperada, CategoriaOrigem.REGRA));
	}

	@Test
	void semPalavraConhecidaEhOutros() {
		assertThat(categorizador.categorizar("pagamento diverso", BigDecimal.TEN))
				.isEqualTo(new Resultado(Categoria.OUTROS, CategoriaOrigem.REGRA));
	}

	@Test
	void comparaPalavrasInteiras() {
		// "luz" não pode casar com "Luzia", nem "gas" com "gasto".
		assertThat(categorizador.categorizar("Pix para Luzia, gasto extra", BigDecimal.TEN).categoria())
				.isEqualTo(Categoria.OUTROS);
	}

	@Test
	void cadaCategoriaAtribuivelTemPeloMenosCincoPalavras() {
		CategorizadorPorRegra.palavras().forEach((categoria, palavras) ->
				assertThat(palavras).as(categoria.name()).hasSizeGreaterThanOrEqualTo(5));
		assertThat(CategorizadorPorRegra.palavras().keySet())
				.containsAll(Categoria.atribuiveis().stream().filter(c -> c != Categoria.OUTROS).toList());
	}

}
