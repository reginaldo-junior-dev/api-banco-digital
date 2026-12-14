package br.com.nexobank.api.admin.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** {@code motivo} é obrigatório para bloquear e ignorado ao desbloquear. */
public record BloqueioRequest(
		@Schema(description = "true bloqueia a conta; false desbloqueia", example = "true")
		@NotNull(message = "Informe se a conta deve ficar bloqueada")
		Boolean bloqueada,

		@Schema(description = "Obrigatório quando bloqueada = true", example = "Suspeita de fraude")
		@Size(max = 200, message = "O motivo deve ter no máximo 200 caracteres")
		String motivo) {
}
