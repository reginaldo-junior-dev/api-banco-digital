package br.com.nexobank.api.auth.dto;

import java.util.UUID;

public record CadastroResponse(UUID usuarioId, String nome, String email, ContaResumo conta) {

	public record ContaResumo(String agencia, String numero) {
	}

}
