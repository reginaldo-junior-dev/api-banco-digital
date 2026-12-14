package br.com.nexobank.api.chavepix.model;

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
@Table(name = "chave_pix")
@Getter
@Setter
@NoArgsConstructor
public class ChavePix {

	@Id
	private UUID id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "conta_id", nullable = false)
	private Conta conta;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 10)
	private TipoChavePix tipo;

	@Column(nullable = false, length = 160, unique = true)
	private String valor;

	@Column(name = "criada_em", nullable = false)
	private OffsetDateTime criadaEm;

}
