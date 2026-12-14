package br.com.nexobank.api.resumo.dto;

import java.math.BigDecimal;

import br.com.nexobank.api.transacao.model.Categoria;

/** {@code percentual} = total ÷ totalSaidas × 100, com 1 casa decimal. */
public record SaidaCategoriaResponse(Categoria categoria, BigDecimal total, BigDecimal percentual) {
}
