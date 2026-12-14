package br.com.nexobank.api.transacao.dto;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

import br.com.nexobank.api.transacao.model.NaturezaTransacao;

/**
 * {@code origem} é nula em depósito e {@code destino} é nulo em saque.
 * {@code saldoAtual} é o saldo da conta de quem fez a operação.
 */
public record TransacaoResponse(UUID id, NaturezaTransacao natureza, BigDecimal valor, String descricao,
		ContaParte origem, ContaParte destino, BigDecimal saldoAtual, OffsetDateTime criadaEm) {
}
