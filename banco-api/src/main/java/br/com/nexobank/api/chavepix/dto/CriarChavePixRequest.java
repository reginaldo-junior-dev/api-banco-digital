package br.com.nexobank.api.chavepix.dto;

import br.com.nexobank.api.chavepix.model.TipoChavePix;
import jakarta.validation.constraints.NotNull;

/**
 * {@code valor} só é informado para TELEFONE. Para CPF, EMAIL e ALEATORIA o sistema define o valor.
 */
public record CriarChavePixRequest(
		@NotNull(message = "O tipo da chave é obrigatório") TipoChavePix tipo,
		String valor) {
}
