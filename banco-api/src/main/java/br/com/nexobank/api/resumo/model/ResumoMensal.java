package br.com.nexobank.api.resumo.model;

import java.time.OffsetDateTime;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Cache da análise em texto do resumo de um mês (seção 8.4). Os totais são sempre recalculados. */
@Entity
@Table(name = "resumo_mensal")
@Getter
@Setter
@NoArgsConstructor
public class ResumoMensal {

	@Id
	private UUID id;

	@Column(name = "conta_id", nullable = false)
	private UUID contaId;

	/** AAAA-MM. */
	@Column(nullable = false, length = 7)
	private String mes;

	@Column(nullable = false, columnDefinition = "text")
	private String analise;

	@Column(name = "gerada_por_ia", nullable = false)
	private boolean geradaPorIa;

	@Column(name = "gerado_em", nullable = false)
	private OffsetDateTime geradoEm;

}
