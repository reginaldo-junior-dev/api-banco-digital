package br.com.nexobank.api.transacao.dto;

import java.math.BigDecimal;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record PixRequest(
		@Schema(description = "Chave Pix de destino (CPF, e-mail, telefone ou aleatória)", example = "bruno@teste.com")
		@NotBlank(message = "A chave de destino é obrigatória")
		String chaveDestino,

		@Schema(description = "Maior que zero, no máximo 2 casas decimais", example = "50.00")
		@NotNull(message = "O valor é obrigatório")
		@Positive(message = "O valor deve ser maior que zero")
		@Digits(integer = 13, fraction = 2, message = "O valor deve ter no máximo 2 casas decimais")
		BigDecimal valor,

		@Schema(description = "Opcional; usada na categorização", example = "Almoço")
		@Size(max = 140, message = "A descrição deve ter no máximo 140 caracteres")
		String descricao) {
}
