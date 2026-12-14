package br.com.nexobank.api.shared.idempotencia;

import java.time.OffsetDateTime;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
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
 * Implementa {@link Persistable} para o Spring Data sempre usar persist (INSERT) numa chave nova.
 * Com merge, uma requisição concorrente que encontrasse a chave já gravada faria UPDATE em vez de
 * falhar na PK, e a operação seria executada duas vezes.
 */
@Entity
@Table(name = "chave_idempotencia")
@Getter
@Setter
@NoArgsConstructor
public class ChaveIdempotencia implements Persistable<ChaveIdempotenciaId> {

	@EmbeddedId
	private ChaveIdempotenciaId id;

	/** SHA-256 (hex) de método + caminho + corpo. */
	@Column(name = "hash_requisicao", nullable = false, length = 64)
	private String hashRequisicao;

	@Column(name = "status_http", nullable = false)
	private int statusHttp;

	@JdbcTypeCode(SqlTypes.JSON)
	@Column(name = "corpo_resposta", nullable = false, columnDefinition = "jsonb")
	private String corpoResposta;

	@Column(name = "criada_em", nullable = false)
	private OffsetDateTime criadaEm;

	@Transient
	private boolean nova = true;

	@Override
	public boolean isNew() {
		return nova;
	}

	@PostLoad
	@PostPersist
	void marcarComoExistente() {
		this.nova = false;
	}

}
