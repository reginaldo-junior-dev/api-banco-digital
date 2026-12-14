package br.com.nexobank.worker.notificacao.model;

import java.time.OffsetDateTime;

import org.springframework.data.domain.Persistable;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Marca que um evento já foi processado por um consumidor (idempotência).
 * Implementa {@link Persistable} para gravar com INSERT: se dois consumos simultâneos do mesmo evento
 * chegarem aqui, o segundo falha na PK em vez de sobrescrever.
 */
@Entity
@Table(name = "evento_processado")
@Getter
@Setter
@NoArgsConstructor
public class EventoProcessado implements Persistable<EventoProcessadoId> {

	@EmbeddedId
	private EventoProcessadoId id;

	@Column(name = "processado_em", nullable = false)
	private OffsetDateTime processadoEm;

	@Transient
	private boolean novo = true;

	@Override
	public boolean isNew() {
		return novo;
	}

	@PostLoad
	@PostPersist
	void marcarComoExistente() {
		this.novo = false;
	}

}
