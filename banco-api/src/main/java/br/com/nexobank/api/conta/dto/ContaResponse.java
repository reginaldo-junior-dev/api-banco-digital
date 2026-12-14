package br.com.nexobank.api.conta.dto;

import java.math.BigDecimal;
import java.util.UUID;

import br.com.nexobank.api.conta.model.StatusConta;

public record ContaResponse(UUID id, String agencia, String numero, BigDecimal saldo, StatusConta status,
		String titular) {
}
