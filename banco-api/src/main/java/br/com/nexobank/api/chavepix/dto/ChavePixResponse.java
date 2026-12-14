package br.com.nexobank.api.chavepix.dto;

import java.time.OffsetDateTime;
import java.util.UUID;

import br.com.nexobank.api.chavepix.model.TipoChavePix;

public record ChavePixResponse(UUID id, TipoChavePix tipo, String valor, OffsetDateTime criadaEm) {
}
