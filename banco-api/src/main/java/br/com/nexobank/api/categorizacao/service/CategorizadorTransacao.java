package br.com.nexobank.api.categorizacao.service;

import java.math.BigDecimal;

import br.com.nexobank.api.transacao.model.Categoria;
import br.com.nexobank.api.transacao.model.CategoriaOrigem;

/**
 * Categoriza um Pix enviado a partir da descrição e do valor (seção 8.3).
 * Implementações: {@link CategorizadorIa} (Spring AI) e {@link CategorizadorPorRegra} (palavras-chave).
 */
public interface CategorizadorTransacao {

	Resultado categorizar(String descricao, BigDecimal valor);

	record Resultado(Categoria categoria, CategoriaOrigem origem) {
	}

}
