package br.com.nexobank.worker.notificacao.model;

import java.time.OffsetDateTime;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "notificacao")
@Getter
@Setter
@NoArgsConstructor
public class Notificacao {

	@Id
	private UUID id;

	@Column(name = "evento_id", nullable = false)
	private UUID eventoId;

	@Column(name = "lancamento_id", nullable = false)
	private UUID lancamentoId;

	@Column(name = "destinatario_email", nullable = false, length = 160)
	private String destinatarioEmail;

	@Column(nullable = false, length = 200)
	private String assunto;

	@Column(nullable = false, columnDefinition = "text")
	private String corpo;

	@Column(name = "enviada_em", nullable = false)
	private OffsetDateTime enviadaEm;

}
