package br.com.nexobank.api.transacao.service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.nexobank.api.chavepix.exception.ChavePixNaoEncontradaException;
import br.com.nexobank.api.chavepix.repository.ChavePixRepository;
import br.com.nexobank.api.conta.model.Conta;
import br.com.nexobank.api.conta.service.ContaService;
import br.com.nexobank.api.shared.util.FusoHorario;
import br.com.nexobank.api.transacao.dto.TransacaoResponse;
import br.com.nexobank.api.transacao.exception.ContaBloqueadaException;
import br.com.nexobank.api.transacao.exception.ContaDestinoIndisponivelException;
import br.com.nexobank.api.transacao.exception.LimiteDiarioExcedidoException;
import br.com.nexobank.api.transacao.exception.LimiteNoturnoExcedidoException;
import br.com.nexobank.api.transacao.exception.LimitePorOperacaoExcedidoException;
import br.com.nexobank.api.transacao.exception.SaldoInsuficienteException;
import br.com.nexobank.api.transacao.exception.TransferenciaParaPropriaContaException;
import br.com.nexobank.api.transacao.model.Lancamento;
import br.com.nexobank.api.transacao.model.NaturezaTransacao;
import br.com.nexobank.api.transacao.model.TipoLancamento;
import br.com.nexobank.api.transacao.model.TipoMovimento;
import br.com.nexobank.api.transacao.model.Transacao;
import br.com.nexobank.api.transacao.repository.LancamentoRepository;

/**
 * Pix entre contas. As regras são validadas na ordem da seção 6.4: a primeira que falhar define o erro.
 */
@Service
public class PixService {

	static final BigDecimal LIMITE_POR_OPERACAO = new BigDecimal("5000.00");
	static final BigDecimal LIMITE_NOTURNO = new BigDecimal("1000.00");
	static final BigDecimal LIMITE_DIARIO = new BigDecimal("10000.00");
	private static final LocalTime INICIO_NOTURNO = LocalTime.of(20, 0);
	private static final LocalTime FIM_NOTURNO = LocalTime.of(6, 0);

	private final ChavePixRepository chavePixRepository;
	private final ContaService contaService;
	private final LancamentoRepository lancamentoRepository;
	private final RegistroTransacao registro;
	private final Clock clock;

	public PixService(ChavePixRepository chavePixRepository, ContaService contaService,
			LancamentoRepository lancamentoRepository, RegistroTransacao registro, Clock clock) {
		this.chavePixRepository = chavePixRepository;
		this.contaService = contaService;
		this.lancamentoRepository = lancamentoRepository;
		this.registro = registro;
		this.clock = clock;
	}

	@Transactional
	public TransacaoResponse transferir(UUID usuarioId, String chaveDestino, BigDecimal valor, String descricao) {
		// 1 e 2: só ids, sem carregar as contas antes do lock (ver ContaService.travarEmOrdem).
		UUID destinoId = chavePixRepository.findContaIdByValor(chaveDestino.trim())
				.orElseThrow(ChavePixNaoEncontradaException::new);
		UUID origemId = contaService.buscarIdDoUsuario(usuarioId);
		if (destinoId.equals(origemId)) {
			throw new TransferenciaParaPropriaContaException();
		}
		// 3 e 4: limites que não dependem do estado das contas.
		if (valor.compareTo(LIMITE_POR_OPERACAO) > 0) {
			throw new LimitePorOperacaoExcedidoException(LIMITE_POR_OPERACAO);
		}
		ZonedDateTime agora = ZonedDateTime.now(clock.withZone(FusoHorario.SAO_PAULO));
		if (horarioNoturno(agora.toLocalTime()) && valor.compareTo(LIMITE_NOTURNO) > 0) {
			throw new LimiteNoturnoExcedidoException(LIMITE_NOTURNO);
		}

		// 5: trava as duas contas em ordem crescente de id. Daqui em diante, status, limite diário e saldo
		// são lidos depois do lock.
		Map<UUID, Conta> contas = contaService.travarEmOrdem(origemId, destinoId);
		Conta origem = contas.get(origemId);
		Conta destino = contas.get(destinoId);

		if (!origem.isAtiva()) {
			throw new ContaBloqueadaException();
		}
		if (!destino.isAtiva()) {
			throw new ContaDestinoIndisponivelException();
		}
		if (enviadoNoDia(origemId, agora.toLocalDate()).add(valor).compareTo(LIMITE_DIARIO) > 0) {
			throw new LimiteDiarioExcedidoException(LIMITE_DIARIO);
		}
		if (origem.getSaldo().compareTo(valor) < 0) {
			throw new SaldoInsuficienteException();
		}

		origem.setSaldo(origem.getSaldo().subtract(valor));
		destino.setSaldo(destino.getSaldo().add(valor));
		Transacao transacao = registro.novaTransacao(NaturezaTransacao.PIX, valor, descricao, origem, destino);
		Lancamento enviado = registro.registrarLancamento(transacao, origem, TipoLancamento.DEBITO,
				TipoMovimento.PIX_ENVIADO);
		Lancamento recebido = registro.registrarLancamento(transacao, destino, TipoLancamento.CREDITO,
				TipoMovimento.PIX_RECEBIDO);
		registro.publicarConclusao(transacao, List.of(enviado, recebido));
		return registro.resposta(transacao, origem);
	}

	/** Das 20:00 às 05:59 (horário de São Paulo). */
	static boolean horarioNoturno(LocalTime hora) {
		return !hora.isBefore(INICIO_NOTURNO) || hora.isBefore(FIM_NOTURNO);
	}

	/** Pix enviados no dia civil de São Paulo. */
	private BigDecimal enviadoNoDia(UUID contaId, LocalDate dia) {
		return lancamentoRepository.somarPixEnviados(contaId,
				dia.atStartOfDay(FusoHorario.SAO_PAULO).toOffsetDateTime(),
				dia.plusDays(1).atStartOfDay(FusoHorario.SAO_PAULO).toOffsetDateTime());
	}

}
