package br.com.nexobank.api.conta.model;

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
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

import br.com.nexobank.api.usuario.model.Usuario;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "conta")
@Getter
@Setter
@NoArgsConstructor
public class Conta {

	@Id
	private UUID id;

	@OneToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "usuario_id", nullable = false, unique = true)
	private Usuario usuario;

	@Column(nullable = false, length = 4)
	private String agencia;

	@Column(nullable = false, length = 8, unique = true)
	private String numero;

	@Column(nullable = false, precision = 15, scale = 2)
	private BigDecimal saldo;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 12)
	private StatusConta status;

	@Column(name = "motivo_bloqueio", length = 200)
	private String motivoBloqueio;

	@Column(name = "criada_em", nullable = false)
	private OffsetDateTime criadaEm;

	public boolean isAtiva() {
		return status == StatusConta.ATIVA;
	}

}
