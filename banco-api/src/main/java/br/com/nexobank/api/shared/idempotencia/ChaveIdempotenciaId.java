package br.com.nexobank.api.shared.idempotencia;

import java.io.Serializable;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/** PK composta (chave, usuario_id): a mesma chave pode ser usada por usuários diferentes. */
@Embeddable
public record ChaveIdempotenciaId(
		@Column(name = "chave", nullable = false) UUID chave,
		@Column(name = "usuario_id", nullable = false) UUID usuarioId) implements Serializable {
}
