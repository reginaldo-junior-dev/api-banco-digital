package br.com.nexobank.api.transacao.repository;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import br.com.nexobank.api.transacao.model.Lancamento;

public interface LancamentoRepository extends JpaRepository<Lancamento, UUID> {

	/** Período semiaberto [de, ate), mais recente primeiro (usa o índice conta_id, criado_em DESC). */
	@Query(value = """
			select l from Lancamento l join fetch l.transacao
			where l.conta.id = :contaId and l.criadoEm >= :de and l.criadoEm < :ate
			order by l.criadoEm desc, l.id desc
			""",
			countQuery = """
					select count(l) from Lancamento l
					where l.conta.id = :contaId and l.criadoEm >= :de and l.criadoEm < :ate
					""")
	Page<Lancamento> buscarExtrato(UUID contaId, OffsetDateTime de, OffsetDateTime ate, Pageable pageable);

	List<Lancamento> findByContaId(UUID contaId);

	/** Soma dos Pix enviados pela conta no período [de, ate) — base do limite diário. */
	@Query("""
			select coalesce(sum(l.valor), 0) from Lancamento l
			where l.conta.id = :contaId
			  and l.tipoMovimento = br.com.nexobank.api.transacao.model.TipoMovimento.PIX_ENVIADO
			  and l.criadoEm >= :de and l.criadoEm < :ate
			""")
	BigDecimal somarPixEnviados(UUID contaId, OffsetDateTime de, OffsetDateTime ate);

}
