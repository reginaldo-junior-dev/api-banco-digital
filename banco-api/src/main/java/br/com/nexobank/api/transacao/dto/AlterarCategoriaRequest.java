package br.com.nexobank.api.transacao.dto;

import br.com.nexobank.api.transacao.model.Categoria;
import jakarta.validation.constraints.NotNull;

public record AlterarCategoriaRequest(@NotNull(message = "A categoria é obrigatória") Categoria categoria) {
}
