package br.com.nexobank.api.chavepix.dto;

import br.com.nexobank.api.chavepix.model.TipoChavePix;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

/**
 * {@code valor} só é informado para TELEFONE. Para CPF, EMAIL e ALEATORIA o sistema define o valor.
 */
@Schema(example = "{ \"tipo\": \"EMAIL\" }")
public record CriarChavePixRequest(
		@Schema(example = "EMAIL")
		@NotNull(message = "O tipo da chave é obrigatório") TipoChavePix tipo,

		@Schema(description = "Só para TELEFONE: +55 + DDD + 8 ou 9 dígitos. Não envie nos outros tipos.",
				example = "+5521999998888")
		String valor) {
}
