package br.com.nexobank.api.auth.dto;

import java.util.UUID;

/**
 * {@code conta} fica nula até a Fase 2, quando o cadastro passa a criar a conta.
 */
public record CadastroResponse(UUID usuarioId, String nome, String email, ContaResumo conta) {

	public record ContaResumo(String agencia, String numero) {
	}

}
