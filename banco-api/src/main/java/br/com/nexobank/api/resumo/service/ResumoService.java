package br.com.nexobank.api.resumo.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;

import br.com.nexobank.api.conta.service.ContaService;
import br.com.nexobank.api.resumo.dto.ResumoResponse;
import br.com.nexobank.api.resumo.dto.SaidaCategoriaResponse;
import br.com.nexobank.api.resumo.model.ResumoMensal;
import br.com.nexobank.api.resumo.repository.ResumoMensalRepository;
import br.com.nexobank.api.resumo.repository.ResumoMensalRepository.Totais;
import br.com.nexobank.api.shared.exception.DadosInvalidosException;
import br.com.nexobank.api.shared.util.FusoHorario;
import br.com.nexobank.api.shared.util.Moeda;
import br.com.nexobank.api.transacao.model.Categoria;

/**
 * Resumo mensal (seção 8.4). Os totais são sempre calculados por SQL; só a análise em texto fica em cache.
 *
 * <p>Cache: a análise gravada para (conta, mês) é reaproveitada se foi gerada depois da última alteração dos
 * lançamentos do mês ({@code gerado_em > max(atualizado_em)}). Uma movimentação nova, uma categorização ou uma
 * recategorização pelo usuário muda {@code atualizado_em} e faz a análise ser gerada de novo.
 */
@Service
public class ResumoService {

	static final String SEM_MOVIMENTACAO = "Não houve movimentações neste mês.";
	private static final DateTimeFormatter MES_ANO = DateTimeFormatter.ofPattern("MM/yyyy");
	private static final BigDecimal CEM = BigDecimal.valueOf(100);
	private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2);

	private final ContaService contaService;
	private final ResumoMensalRepository repository;
	private final AnaliseIa analiseIa;
	private final Clock clock;

	public ResumoService(ContaService contaService, ResumoMensalRepository repository, AnaliseIa analiseIa,
			Clock clock) {
		this.contaService = contaService;
		this.repository = repository;
		this.analiseIa = analiseIa;
		this.clock = clock;
	}

	/** Sem {@code mes}, usa o mês atual de São Paulo. Mês futuro → 400. */
	public ResumoResponse gerar(UUID usuarioId, YearMonth mes) {
		YearMonth atual = YearMonth.now(clock.withZone(FusoHorario.SAO_PAULO));
		YearMonth alvo = mes == null ? atual : mes;
		if (alvo.isAfter(atual)) {
			throw new DadosInvalidosException("mes", "Não é possível consultar o resumo de um mês futuro");
		}

		UUID contaId = contaService.buscarIdDoUsuario(usuarioId);
		OffsetDateTime de = alvo.atDay(1).atStartOfDay(FusoHorario.SAO_PAULO).toOffsetDateTime();
		OffsetDateTime ate = alvo.plusMonths(1).atDay(1).atStartOfDay(FusoHorario.SAO_PAULO).toOffsetDateTime();

		Totais totais = repository.totais(contaId, de, ate);
		if (totais.getQuantidade() == 0) {
			return new ResumoResponse(alvo.toString(), ZERO, ZERO, List.of(), ZERO, SEM_MOVIMENTACAO, false);
		}

		BigDecimal entradas = duasCasas(totais.getEntradas());
		BigDecimal saidas = duasCasas(totais.getSaidas());
		List<SaidaCategoriaResponse> porCategoria = repository.saidasPorCategoria(contaId, de, ate).stream()
				.map(t -> new SaidaCategoriaResponse(Categoria.valueOf(t.getCategoria()), duasCasas(t.getTotal()),
						percentual(t.getTotal(), saidas)))
				.sorted(Comparator.comparing(SaidaCategoriaResponse::total).reversed()
						.thenComparing(s -> s.categoria().name()))
				.toList();
		BigDecimal naoCategorizado = duasCasas(totais.getNaoCategorizado());

		Analise analise = analiseEmCache(contaId, alvo, totais.getUltimaAtualizacao())
				.orElseGet(() -> gerarAnalise(contaId, alvo, entradas, saidas, porCategoria, naoCategorizado));
		return new ResumoResponse(alvo.toString(), entradas, saidas, porCategoria, naoCategorizado, analise.texto(),
				analise.geradaPorIa());
	}

	private Optional<Analise> analiseEmCache(UUID contaId, YearMonth mes, Instant ultimaAtualizacao) {
		return repository.findByContaIdAndMes(contaId, mes.toString())
				.filter(cache -> cache.getGeradoEm().toInstant().isAfter(ultimaAtualizacao))
				.map(cache -> new Analise(cache.getAnalise(), cache.isGeradaPorIa()));
	}

	private Analise gerarAnalise(UUID contaId, YearMonth mes, BigDecimal entradas, BigDecimal saidas,
			List<SaidaCategoriaResponse> porCategoria, BigDecimal naoCategorizado) {
		String categorias = porCategoria.isEmpty() ? "nenhuma"
				: porCategoria.stream()
						.map(s -> s.categoria().nome() + " " + Moeda.formatar(s.total()) + " (" + s.percentual() + "%)")
						.collect(Collectors.joining("; "));
		Analise analise = analiseIa.gerar(new AnaliseIa.Totais(mes.format(MES_ANO), semSimbolo(entradas),
						semSimbolo(saidas), categorias, semSimbolo(naoCategorizado)))
				.map(texto -> new Analise(texto, true))
				.orElseGet(() -> new Analise(template(mes, entradas, saidas, porCategoria), false));
		repository.gravar(UUID.randomUUID(), contaId, mes.toString(), analise.texto(), analise.geradaPorIa(),
				OffsetDateTime.now(clock));
		return analise;
	}

	/** "Em 12/2026 você recebeu R$ X e gastou R$ Y. Sua maior categoria de gasto foi Z (N%)." */
	static String template(YearMonth mes, BigDecimal entradas, BigDecimal saidas,
			List<SaidaCategoriaResponse> porCategoria) {
		StringBuilder texto = new StringBuilder("Em ").append(mes.format(MES_ANO))
				.append(" você recebeu ").append(Moeda.formatar(entradas))
				.append(" e gastou ").append(Moeda.formatar(saidas)).append('.');
		if (!porCategoria.isEmpty()) {
			SaidaCategoriaResponse maior = porCategoria.getFirst();
			texto.append(" Sua maior categoria de gasto foi ").append(maior.categoria().nome())
					.append(" (").append(percentualBr(maior.percentual())).append("%).");
		}
		return texto.toString();
	}

	static BigDecimal percentual(BigDecimal total, BigDecimal saidas) {
		if (saidas.signum() == 0) {
			return BigDecimal.ZERO.setScale(1);
		}
		return total.multiply(CEM).divide(saidas, 1, RoundingMode.HALF_UP);
	}

	private static String percentualBr(BigDecimal percentual) {
		return new DecimalFormat("0.0", DecimalFormatSymbols.getInstance(Locale.of("pt", "BR"))).format(percentual);
	}

	private static BigDecimal duasCasas(BigDecimal valor) {
		return valor.setScale(2, RoundingMode.UNNECESSARY);
	}

	private static String semSimbolo(BigDecimal valor) {
		return Moeda.formatar(valor).substring(3);
	}

	private record Analise(String texto, boolean geradaPorIa) {
	}

}
