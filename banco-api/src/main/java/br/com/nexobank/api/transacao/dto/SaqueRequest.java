package br.com.nexobank.api.transacao.dto;

import java.math.BigDecimal;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record SaqueRequest(
		@Schema(description = "Maior que zero, no máximo 2 casas decimais", example = "100.00")
		@NotNull(message = "O valor é obrigatório")
		@Positive(message = "O valor deve ser maior que zero")
		@Digits(integer = 13, fraction = 2, message = "O valor deve ter no máximo 2 casas decimais")
		BigDecimal valor) {
}
