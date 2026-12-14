package br.com.nexobank.api.transacao.dto;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

import br.com.nexobank.api.transacao.model.TipoLancamento;
import br.com.nexobank.api.transacao.model.TipoMovimento;

/**
 * Item do extrato. {@code contraparte} é o nome mascarado da outra conta (só em Pix).
 * {@code categoria} e {@code categoriaOrigem} ficam nulos até a categorização (Fase 5).
 */
public record LancamentoExtratoResponse(UUID id, UUID transacaoId, TipoLancamento tipo,
		TipoMovimento tipoMovimento, BigDecimal valor, BigDecimal saldoApos, String descricao, String contraparte,
		String categoria, String categoriaOrigem, OffsetDateTime criadoEm) {
}
