package br.com.nexobank.api.transacao.dto;

import br.com.nexobank.api.transacao.model.Categoria;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

public record AlterarCategoriaRequest(
		@Schema(description = "Uma das 10 categorias atribuíveis (RECEITA e SAQUE não são permitidas)",
				example = "ALIMENTACAO")
		@NotNull(message = "A categoria é obrigatória") Categoria categoria) {
}
