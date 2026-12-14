package br.com.nexobank.api.transacao.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Component;

import br.com.nexobank.api.config.RabbitConfig;
import br.com.nexobank.api.conta.model.Conta;
import br.com.nexobank.api.shared.outbox.OutboxService;
import br.com.nexobank.api.shared.util.FusoHorario;
import br.com.nexobank.api.transacao.dto.ContaParte;
import br.com.nexobank.api.transacao.dto.TransacaoConcluidaEvento;
import br.com.nexobank.api.transacao.dto.TransacaoConcluidaEvento.LancamentoEvento;
import br.com.nexobank.api.transacao.dto.TransacaoResponse;
import br.com.nexobank.api.transacao.model.Lancamento;
import br.com.nexobank.api.transacao.model.NaturezaTransacao;
import br.com.nexobank.api.transacao.model.TipoLancamento;
import br.com.nexobank.api.transacao.model.TipoMovimento;
import br.com.nexobank.api.transacao.model.Transacao;
import br.com.nexobank.api.transacao.repository.LancamentoRepository;
import br.com.nexobank.api.transacao.repository.TransacaoRepository;

/**
 * Grava transações e lançamentos (linhas do extrato), comum a depósito, saque e Pix.
 * Deve ser chamado dentro da transação da operação, depois de o saldo já ter sido atualizado.
 */
@Component
public class RegistroTransacao {

	private final TransacaoRepository transacaoRepository;
	private final LancamentoRepository lancamentoRepository;
	private final OutboxService outboxService;
	private final Clock clock;

	public RegistroTransacao(TransacaoRepository transacaoRepository, LancamentoRepository lancamentoRepository,
			OutboxService outboxService, Clock clock) {
		this.transacaoRepository = transacaoRepository;
		this.lancamentoRepository = lancamentoRepository;
		this.outboxService = outboxService;
		this.clock = clock;
	}

	public Transacao novaTransacao(NaturezaTransacao natureza, BigDecimal valor, String descricao, Conta origem,
			Conta destino) {
		Transacao transacao = new Transacao();
		transacao.setId(UUID.randomUUID());
		transacao.setNatureza(natureza);
		// Sempre com 2 casas na resposta ("50.0" vira "50.00"). A validação já garante no máximo 2 casas,
		// então nada é arredondado.
		transacao.setValor(valor.setScale(2, RoundingMode.UNNECESSARY));
		transacao.setDescricao(descricao == null || descricao.isBlank() ? null : descricao.trim());
		transacao.setContaOrigem(origem);
		transacao.setContaDestino(destino);
		transacao.setCriadaEm(OffsetDateTime.now(clock));
		return transacaoRepository.save(transacao);
	}

	/** O {@code saldo_apos} é o saldo atual da conta, que já deve estar atualizado. */
	public Lancamento registrarLancamento(Transacao transacao, Conta conta, TipoLancamento tipo,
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
		return lancamentoRepository.save(lancamento);
	}

	/**
	 * Grava o evento TRANSACAO_CONCLUIDA na outbox, na mesma transação da operação (seção 7.3).
	 * Uma operação repetida pela idempotência não passa por aqui, então não gera evento novo.
	 */
	public void publicarConclusao(Transacao transacao, List<Lancamento> lancamentos) {
		UUID eventoId = UUID.randomUUID();
		List<LancamentoEvento> itens = lancamentos.stream()
				.map(l -> new LancamentoEvento(l.getId(), l.getConta().getId(), l.getTipo(), l.getTipoMovimento(),
						l.getConta().getUsuario().getNome(), l.getConta().getUsuario().getEmail(), l.getSaldoApos()))
				.toList();
		TransacaoConcluidaEvento evento = new TransacaoConcluidaEvento(eventoId, TransacaoConcluidaEvento.TIPO,
				FusoHorario.emUtc(transacao.getCriadaEm()), transacao.getId(), transacao.getNatureza(),
				transacao.getValor(), transacao.getDescricao(), itens);
		outboxService.registrar(eventoId, TransacaoConcluidaEvento.TIPO, RabbitConfig.ROUTING_TRANSACAO_CONCLUIDA,
				evento);
	}

	/** {@code saldoAtual} é o saldo da conta de quem fez a operação. */
	public TransacaoResponse resposta(Transacao transacao, Conta contaDoSolicitante) {
		return new TransacaoResponse(transacao.getId(), transacao.getNatureza(), transacao.getValor(),
				transacao.getDescricao(), ContaParte.de(transacao.getContaOrigem()),
				ContaParte.de(transacao.getContaDestino()), contaDoSolicitante.getSaldo(),
				FusoHorario.emUtc(transacao.getCriadaEm()));
	}

}
