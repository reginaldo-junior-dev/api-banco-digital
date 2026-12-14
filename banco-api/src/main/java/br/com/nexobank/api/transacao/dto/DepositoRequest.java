package br.com.nexobank.api.transacao.dto;

import java.math.BigDecimal;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record DepositoRequest(
		@Schema(description = "Maior que zero, no máximo 2 casas decimais", example = "500.00")
		@NotNull(message = "O valor é obrigatório")
		@Positive(message = "O valor deve ser maior que zero")
		@Digits(integer = 13, fraction = 2, message = "O valor deve ter no máximo 2 casas decimais")
		BigDecimal valor,

		@Schema(description = "Opcional", example = "Salário")
		@Size(max = 140, message = "A descrição deve ter no máximo 140 caracteres")
		String descricao) {
}
