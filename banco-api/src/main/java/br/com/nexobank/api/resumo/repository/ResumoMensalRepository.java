package br.com.nexobank.api.resumo.repository;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

import br.com.nexobank.api.resumo.model.ResumoMensal;

public interface ResumoMensalRepository extends JpaRepository<ResumoMensal, UUID> {

	Optional<ResumoMensal> findByContaIdAndMes(UUID contaId, String mes);

	/** Grava ou substitui a análise do mês (uma por conta e mês). */
	@Modifying
	@Transactional
	@Query(value = """
			insert into resumo_mensal (id, conta_id, mes, analise, gerada_por_ia, gerado_em)
			values (:id, :contaId, :mes, :analise, :geradaPorIa, :geradoEm)
			on conflict (conta_id, mes) do update
			set analise = excluded.analise, gerada_por_ia = excluded.gerada_por_ia, gerado_em = excluded.gerado_em
			""", nativeQuery = true)
	void gravar(UUID id, UUID contaId, String mes, String analise, boolean geradaPorIa, OffsetDateTime geradoEm);

	/** Quantidade de lançamentos, total de créditos, total de débitos e última atualização do período. */
	@Query(value = """
			select count(*) as quantidade,
			       coalesce(sum(case when tipo = 'CREDITO' then valor end), 0) as entradas,
			       coalesce(sum(case when tipo = 'DEBITO' then valor end), 0) as saidas,
			       coalesce(sum(case when tipo = 'DEBITO' and categoria is null then valor end), 0) as nao_categorizado,
			       max(atualizado_em) as ultima_atualizacao
			from lancamento
			where conta_id = :contaId and criado_em >= :de and criado_em < :ate
			""", nativeQuery = true)
	Totais totais(UUID contaId, OffsetDateTime de, OffsetDateTime ate);

	/** Débitos categorizados do período, somados por categoria. */
	@Query(value = """
			select categoria, sum(valor) as total
			from lancamento
			where conta_id = :contaId and criado_em >= :de and criado_em < :ate
			  and tipo = 'DEBITO' and categoria is not null
			group by categoria
			""", nativeQuery = true)
	List<TotalCategoria> saidasPorCategoria(UUID contaId, OffsetDateTime de, OffsetDateTime ate);

	interface Totais {
		long getQuantidade();

		BigDecimal getEntradas();

		BigDecimal getSaidas();

		BigDecimal getNaoCategorizado();

		/** A consulta nativa devolve timestamptz como Instant. */
		Instant getUltimaAtualizacao();
	}

	interface TotalCategoria {
		String getCategoria();

		BigDecimal getTotal();
	}

}
