package br.com.nexobank.api.transacao.dto;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import br.com.nexobank.api.transacao.model.NaturezaTransacao;
import br.com.nexobank.api.transacao.model.TipoLancamento;
import br.com.nexobank.api.transacao.model.TipoMovimento;

/**
 * Evento TRANSACAO_CONCLUIDA (seção 8.2), routing key {@code transacao.concluida}.
 * O worker tem a sua própria cópia deste contrato (não há módulo compartilhado).
 */
public record TransacaoConcluidaEvento(UUID eventoId, String tipo, OffsetDateTime ocorridoEm, UUID transacaoId,
		NaturezaTransacao natureza, BigDecimal valor, String descricao, List<LancamentoEvento> lancamentos) {

	public static final String TIPO = "TRANSACAO_CONCLUIDA";

	public record LancamentoEvento(UUID lancamentoId, UUID contaId, TipoLancamento tipo, TipoMovimento tipoMovimento,
			String titularNome, String titularEmail, BigDecimal saldoApos) {
	}

}
