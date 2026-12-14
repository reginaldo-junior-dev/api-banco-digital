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

/**
 * Linha do extrato. A categoria é preenchida de forma assíncrona pelo consumer de categorização, ou pelo usuário.
 * {@code atualizadoEm} muda sempre que a categoria muda (é a base do cache do resumo mensal).
 */
@Entity
@Table(name = "lancamento")
@Getter
@Setter
@NoArgsConstructor
public class Lancamento {

	@Id
	private UUID id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "transacao_id", nullable = false)
	private Transacao transacao;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "conta_id", nullable = false)
	private Conta conta;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 7)
	private TipoLancamento tipo;

	@Enumerated(EnumType.STRING)
	@Column(name = "tipo_movimento", nullable = false, length = 12)
	private TipoMovimento tipoMovimento;

	@Column(nullable = false, precision = 15, scale = 2)
	private BigDecimal valor;

	@Column(name = "saldo_apos", nullable = false, precision = 15, scale = 2)
	private BigDecimal saldoApos;

	/** Nula até ser categorizado (seção 8.3). */
	@Enumerated(EnumType.STRING)
	@Column(length = 25)
	private Categoria categoria;

	@Enumerated(EnumType.STRING)
	@Column(name = "categoria_origem", length = 10)
	private CategoriaOrigem categoriaOrigem;

	@Column(name = "criado_em", nullable = false)
	private OffsetDateTime criadoEm;

	@Column(name = "atualizado_em", nullable = false)
	private OffsetDateTime atualizadoEm;

}
