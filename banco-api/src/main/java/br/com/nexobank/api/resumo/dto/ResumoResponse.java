package br.com.nexobank.api.resumo.dto;

import java.math.BigDecimal;
import java.util.List;

public record ResumoResponse(String mes, BigDecimal totalEntradas, BigDecimal totalSaidas,
		List<SaidaCategoriaResponse> saidasPorCategoria, BigDecimal naoCategorizado, String analise,
		boolean analiseGeradaPorIa) {
}
