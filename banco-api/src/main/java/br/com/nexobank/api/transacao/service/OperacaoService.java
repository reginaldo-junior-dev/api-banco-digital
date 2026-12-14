package br.com.nexobank.api.transacao.service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.nexobank.api.conta.model.Conta;
import br.com.nexobank.api.conta.service.ContaService;
import br.com.nexobank.api.transacao.dto.TransacaoResponse;
import br.com.nexobank.api.transacao.exception.ContaBloqueadaException;
import br.com.nexobank.api.transacao.exception.LimitePorOperacaoExcedidoException;
import br.com.nexobank.api.transacao.exception.SaldoInsuficienteException;
import br.com.nexobank.api.transacao.model.Lancamento;
import br.com.nexobank.api.transacao.model.NaturezaTransacao;
import br.com.nexobank.api.transacao.model.TipoLancamento;
import br.com.nexobank.api.transacao.model.TipoMovimento;
import br.com.nexobank.api.transacao.model.Transacao;

/**
 * Depósito e saque simulados na própria conta.
 * Saldo e status são lidos depois do lock da conta (seção 7.1).
 */
@Service
public class OperacaoService {

	static final BigDecimal LIMITE_DEPOSITO = new BigDecimal("50000.00");
	static final BigDecimal LIMITE_SAQUE = new BigDecimal("2000.00");

	private final ContaService contaService;
	private final RegistroTransacao registro;

	public OperacaoService(ContaService contaService, RegistroTransacao registro) {
		this.contaService = contaService;
		this.registro = registro;
	}

	@Transactional
	public TransacaoResponse depositar(UUID usuarioId, BigDecimal valor, String descricao) {
		if (valor.compareTo(LIMITE_DEPOSITO) > 0) {
			throw new LimitePorOperacaoExcedidoException(LIMITE_DEPOSITO);
		}
		Conta conta = contaService.buscarDoUsuarioComLock(usuarioId);
		if (!conta.isAtiva()) {
			throw new ContaBloqueadaException();
		}

		conta.setSaldo(conta.getSaldo().add(valor));
		Transacao transacao = registro.novaTransacao(NaturezaTransacao.DEPOSITO, valor, descricao, null, conta);
		Lancamento credito = registro.registrarLancamento(transacao, conta, TipoLancamento.CREDITO,
				TipoMovimento.DEPOSITO);
		registro.publicarConclusao(transacao, List.of(credito));
		return registro.resposta(transacao, conta);
	}

	@Transactional
	public TransacaoResponse sacar(UUID usuarioId, BigDecimal valor) {
		if (valor.compareTo(LIMITE_SAQUE) > 0) {
			throw new LimitePorOperacaoExcedidoException(LIMITE_SAQUE);
		}
		Conta conta = contaService.buscarDoUsuarioComLock(usuarioId);
		if (!conta.isAtiva()) {
			throw new ContaBloqueadaException();
		}
		if (conta.getSaldo().compareTo(valor) < 0) {
			throw new SaldoInsuficienteException();
		}

		conta.setSaldo(conta.getSaldo().subtract(valor));
		Transacao transacao = registro.novaTransacao(NaturezaTransacao.SAQUE, valor, null, conta, null);
		Lancamento debito = registro.registrarLancamento(transacao, conta, TipoLancamento.DEBITO,
				TipoMovimento.SAQUE);
		registro.publicarConclusao(transacao, List.of(debito));
		return registro.resposta(transacao, conta);
	}

	/**
	 * Ajuste interno (uso do sistema, nunca exposto na API): leva o saldo da conta ao valor-alvo com um depósito ou
	 * saque de ajuste. Não aplica limites de operação nem checa o status da conta. Grava lançamento e evento na
	 * outbox como uma operação normal. Sem diferença, não faz nada.
	 */
	@Transactional
	public Optional<TransacaoResponse> ajustarSaldo(UUID usuarioId, BigDecimal saldoAlvo, String descricao) {
		Conta conta = contaService.buscarDoUsuarioComLock(usuarioId);
		BigDecimal diferenca = saldoAlvo.subtract(conta.getSaldo());
		if (diferenca.signum() == 0) {
			return Optional.empty();
		}

		conta.setSaldo(saldoAlvo);
		Transacao transacao;
		Lancamento lancamento;
		if (diferenca.signum() > 0) {
			transacao = registro.novaTransacao(NaturezaTransacao.DEPOSITO, diferenca, descricao, null, conta);
			lancamento = registro.registrarLancamento(transacao, conta, TipoLancamento.CREDITO,
					TipoMovimento.DEPOSITO);
		} else {
			transacao = registro.novaTransacao(NaturezaTransacao.SAQUE, diferenca.negate(), descricao, conta, null);
			lancamento = registro.registrarLancamento(transacao, conta, TipoLancamento.DEBITO, TipoMovimento.SAQUE);
		}
		registro.publicarConclusao(transacao, List.of(lancamento));
		return Optional.of(registro.resposta(transacao, conta));
	}

}
