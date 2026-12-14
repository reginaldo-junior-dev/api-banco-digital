package br.com.nexobank.api.admin.dto;

import java.math.BigDecimal;
import java.util.UUID;

import br.com.nexobank.api.conta.model.StatusConta;

/** Conta vista pelo admin: titular com o nome completo (sem máscara). */
public record ContaAdminResponse(UUID id, String agencia, String numero, String titular, String email,
		BigDecimal saldo, StatusConta status, String motivoBloqueio) {
}
