package br.com.nexobank.api.shared.outbox;

import java.time.OffsetDateTime;
import java.util.UUID;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import org.springframework.data.domain.Persistable;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Evento a publicar no RabbitMQ. O id é o {@code eventoId} do evento.
 * Implementa {@link Persistable} para o Spring Data gravar com INSERT direto (o id vem preenchido).
 */
@Entity
@Table(name = "outbox_evento")
@Getter
@Setter
@NoArgsConstructor
public class OutboxEvento implements Persistable<UUID> {

	@Id
	private UUID id;

	@Column(nullable = false, length = 40)
	private String tipo;

	@Column(name = "routing_key", nullable = false, length = 60)
	private String routingKey;

	@JdbcTypeCode(SqlTypes.JSON)
	@Column(nullable = false, columnDefinition = "jsonb")
	private String payload;

	@Column(name = "criado_em", nullable = false)
	private OffsetDateTime criadoEm;

	@Column(name = "publicado_em")
	private OffsetDateTime publicadoEm;

	@Column(nullable = false)
	private int tentativas;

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
