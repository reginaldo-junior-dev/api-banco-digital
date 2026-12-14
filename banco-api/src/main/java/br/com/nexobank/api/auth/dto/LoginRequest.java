package br.com.nexobank.api.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

public record LoginRequest(
		@Schema(example = "ana@teste.com") @NotBlank(message = "O e-mail é obrigatório") String email,
		@Schema(example = "senha1234") @NotBlank(message = "A senha é obrigatória") String senha) {
}
