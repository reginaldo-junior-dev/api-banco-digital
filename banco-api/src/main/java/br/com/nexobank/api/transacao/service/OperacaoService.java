package br.com.nexobank.api.transacao.service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.nexobank.api.conta.model.Conta;
import br.com.nexobank.api.conta.service.ContaService;
import br.com.nexobank.api.shared.util.FusoHorario;
import br.com.nexobank.api.transacao.dto.ContaParte;
import br.com.nexobank.api.transacao.dto.TransacaoResponse;
import br.com.nexobank.api.transacao.exception.ContaBloqueadaException;
import br.com.nexobank.api.transacao.exception.LimitePorOperacaoExcedidoException;
import br.com.nexobank.api.transacao.exception.SaldoInsuficienteException;
import br.com.nexobank.api.transacao.model.Lancamento;
import br.com.nexobank.api.transacao.model.NaturezaTransacao;
import br.com.nexobank.api.transacao.model.TipoLancamento;
import br.com.nexobank.api.transacao.model.TipoMovimento;
import br.com.nexobank.api.transacao.model.Transacao;
import br.com.nexobank.api.transacao.repository.LancamentoRepository;
import br.com.nexobank.api.transacao.repository.TransacaoRepository;

/**
 * Depósito e saque simulados na própria conta.
 * Saldo e status são lidos depois do lock da conta (seção 7.1).
 */
@Service
public class OperacaoService {

	static final BigDecimal LIMITE_DEPOSITO = new BigDecimal("50000.00");
	static final BigDecimal LIMITE_SAQUE = new BigDecimal("2000.00");

	private final ContaService contaService;
	private final TransacaoRepository transacaoRepository;
	private final LancamentoRepository lancamentoRepository;
	private final Clock clock;

	public OperacaoService(ContaService contaService, TransacaoRepository transacaoRepository,
			LancamentoRepository lancamentoRepository, Clock clock) {
		this.contaService = contaService;
		this.transacaoRepository = transacaoRepository;
		this.lancamentoRepository = lancamentoRepository;
		this.clock = clock;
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
		Transacao transacao = novaTransacao(NaturezaTransacao.DEPOSITO, valor, descricao, null, conta);
		registrarLancamento(transacao, conta, TipoLancamento.CREDITO, TipoMovimento.DEPOSITO);
		return resposta(transacao, conta);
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
		Transacao transacao = novaTransacao(NaturezaTransacao.SAQUE, valor, null, conta, null);
		registrarLancamento(transacao, conta, TipoLancamento.DEBITO, TipoMovimento.SAQUE);
		return resposta(transacao, conta);
	}

	private Transacao novaTransacao(NaturezaTransacao natureza, BigDecimal valor, String descricao, Conta origem,
			Conta destino) {
		Transacao transacao = new Transacao();
		transacao.setId(UUID.randomUUID());
		transacao.setNatureza(natureza);
		transacao.setValor(valor);
		transacao.setDescricao(descricao == null || descricao.isBlank() ? null : descricao.trim());
		transacao.setContaOrigem(origem);
		transacao.setContaDestino(destino);
		transacao.setCriadaEm(OffsetDateTime.now(clock));
		return transacaoRepository.save(transacao);
	}

	private void registrarLancamento(Transacao transacao, Conta conta, TipoLancamento tipo,
			TipoMovimento tipoMovimento) {
		Lancamento lancamento = new Lancamento();
		lancamento.setId(UUID.randomUUID());
		lancamento.setTransacao(transacao);
		lancamento.setConta(conta);
		lancamento.setTipo(tipo);
		lancamento.setTipoMovimento(tipoMovimento);
		lancamento.setValor(transacao.getValor());
		lancamento.setSaldoApos(conta.getSaldo());
		lancamento.setCriadoEm(transacao.getCriadaEm());
		lancamento.setAtualizadoEm(transacao.getCriadaEm());
		lancamentoRepository.save(lancamento);
	}

	private static TransacaoResponse resposta(Transacao transacao, Conta contaDoSolicitante) {
		return new TransacaoResponse(transacao.getId(), transacao.getNatureza(), transacao.getValor(),
				transacao.getDescricao(), ContaParte.de(transacao.getContaOrigem()),
				ContaParte.de(transacao.getContaDestino()), contaDoSolicitante.getSaldo(),
				FusoHorario.emUtc(transacao.getCriadaEm()));
	}

}
