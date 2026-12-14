package br.com.nexobank.api.transacao.model;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import br.com.nexobank.api.conta.model.Conta;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "transacao")
@Getter
@Setter
@NoArgsConstructor
public class Transacao {

	@Id
	private UUID id;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 10)
	private NaturezaTransacao natureza;

	@Column(nullable = false, precision = 15, scale = 2)
	private BigDecimal valor;

	@Column(length = 140)
	private String descricao;

	/** Nulo em DEPOSITO. */
	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "conta_origem_id")
	private Conta contaOrigem;

	/** Nulo em SAQUE. */
	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "conta_destino_id")
	private Conta contaDestino;

	@Column(name = "criada_em", nullable = false)
	private OffsetDateTime criadaEm;

}
