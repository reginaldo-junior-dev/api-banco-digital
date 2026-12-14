package br.com.nexobank.worker.notificacao.dto;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import br.com.nexobank.worker.notificacao.model.TipoMovimento;

/**
 * Cópia do contrato do evento TRANSACAO_CONCLUIDA (seção 8.2). Não há módulo compartilhado com a banco-api.
 */
public record TransacaoConcluidaEvento(UUID eventoId, String tipo, OffsetDateTime ocorridoEm, UUID transacaoId,
		String natureza, BigDecimal valor, String descricao, List<LancamentoEvento> lancamentos) {

	public record LancamentoEvento(UUID lancamentoId, UUID contaId, String tipo, TipoMovimento tipoMovimento,
			String titularNome, String titularEmail, BigDecimal saldoApos) {
	}

}
