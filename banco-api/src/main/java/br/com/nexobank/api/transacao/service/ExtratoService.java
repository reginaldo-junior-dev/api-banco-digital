package br.com.nexobank.api.transacao.service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.nexobank.api.conta.model.Conta;
import br.com.nexobank.api.conta.service.ContaService;
import br.com.nexobank.api.shared.exception.DadosInvalidosException;
import br.com.nexobank.api.shared.util.FusoHorario;
import br.com.nexobank.api.shared.util.Mascaras;
import br.com.nexobank.api.shared.util.PaginaResponse;
import br.com.nexobank.api.transacao.dto.LancamentoExtratoResponse;
import br.com.nexobank.api.transacao.model.Lancamento;
import br.com.nexobank.api.transacao.model.Transacao;
import br.com.nexobank.api.transacao.repository.LancamentoRepository;

@Service
public class ExtratoService {

	static final int DIAS_PADRAO = 30;
	static final int DIAS_MAXIMO = 90;

	private final ContaService contaService;
	private final LancamentoRepository lancamentoRepository;
	private final Clock clock;

	public ExtratoService(ContaService contaService, LancamentoRepository lancamentoRepository, Clock clock) {
		this.contaService = contaService;
		this.lancamentoRepository = lancamentoRepository;
		this.clock = clock;
	}

	/**
	 * {@code inicio} e {@code fim} são datas de São Paulo, inclusivas. Sem datas: os últimos 30 dias
	 * contando hoje. Com só uma delas, a outra é completada para formar 30 dias.
	 */
	@Transactional(readOnly = true)
	public PaginaResponse<LancamentoExtratoResponse> consultar(UUID usuarioId, LocalDate inicio, LocalDate fim,
			int pagina, int tamanho) {
		LocalDate hoje = LocalDate.now(clock.withZone(FusoHorario.SAO_PAULO));
		if (inicio == null && fim == null) {
			fim = hoje;
		}
		if (inicio == null) {
			inicio = fim.minusDays(DIAS_PADRAO - 1);
		} else if (fim == null) {
			LocalDate fimPadrao = inicio.plusDays(DIAS_PADRAO - 1);
			fim = fimPadrao.isAfter(hoje) ? hoje : fimPadrao;
		}
		if (inicio.isAfter(fim)) {
			throw new DadosInvalidosException("inicio", "A data de início deve ser anterior ou igual à data de fim");
		}
		if (ChronoUnit.DAYS.between(inicio, fim) + 1 > DIAS_MAXIMO) {
			throw new DadosInvalidosException("fim", "O intervalo máximo do extrato é de " + DIAS_MAXIMO + " dias");
		}

		Conta conta = contaService.buscarDoUsuario(usuarioId);
		OffsetDateTime de = inicio.atStartOfDay(FusoHorario.SAO_PAULO).toOffsetDateTime();
		OffsetDateTime ate = fim.plusDays(1).atStartOfDay(FusoHorario.SAO_PAULO).toOffsetDateTime();
		return PaginaResponse.de(
				lancamentoRepository.buscarExtrato(conta.getId(), de, ate, PageRequest.of(pagina, tamanho)),
				ExtratoService::paraItem);
	}

	private static LancamentoExtratoResponse paraItem(Lancamento lancamento) {
		Transacao transacao = lancamento.getTransacao();
		return new LancamentoExtratoResponse(lancamento.getId(), transacao.getId(), lancamento.getTipo(),
				lancamento.getTipoMovimento(), lancamento.getValor(), lancamento.getSaldoApos(),
				transacao.getDescricao(), contraparte(lancamento), lancamento.getCategoria(),
				lancamento.getCategoriaOrigem(), FusoHorario.emUtc(lancamento.getCriadoEm()));
	}

	/** Só existe em Pix: o nome mascarado de quem recebeu (enviado) ou de quem enviou (recebido). */
	private static String contraparte(Lancamento lancamento) {
		Transacao transacao = lancamento.getTransacao();
		Conta outra = switch (lancamento.getTipoMovimento()) {
			case PIX_ENVIADO -> transacao.getContaDestino();
			case PIX_RECEBIDO -> transacao.getContaOrigem();
			case DEPOSITO, SAQUE -> null;
		};
		return outra == null ? null : Mascaras.titular(outra.getUsuario().getNome());
	}

}
