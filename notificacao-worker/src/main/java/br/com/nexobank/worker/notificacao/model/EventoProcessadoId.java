package br.com.nexobank.worker.notificacao.model;

import java.io.Serializable;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

@Embeddable
public record EventoProcessadoId(
		@Column(name = "evento_id", nullable = false) UUID eventoId,
		@Column(name = "consumidor", nullable = false, length = 40) String consumidor) implements Serializable {
}
