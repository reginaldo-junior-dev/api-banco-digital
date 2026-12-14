package br.com.nexobank.api.categorizacao.service;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import br.com.nexobank.api.categorizacao.model.EventoProcessado;
import br.com.nexobank.api.categorizacao.model.EventoProcessadoId;
import br.com.nexobank.api.categorizacao.repository.EventoProcessadoRepository;
import br.com.nexobank.api.categorizacao.service.CategorizadorTransacao.Resultado;
import br.com.nexobank.api.transacao.dto.TransacaoConcluidaEvento;
import br.com.nexobank.api.transacao.dto.TransacaoConcluidaEvento.LancamentoEvento;
import br.com.nexobank.api.transacao.model.Categoria;
import br.com.nexobank.api.transacao.model.CategoriaOrigem;
import br.com.nexobank.api.transacao.model.TipoLancamento;
import br.com.nexobank.api.transacao.model.TipoMovimento;
import br.com.nexobank.api.transacao.repository.LancamentoRepository;

/**
 * Categoriza os lançamentos de um evento TRANSACAO_CONCLUIDA (tabela da seção 8.3).
 *
 * <p>Idempotente: o evento é ignorado se já estiver em evento_processado (consumidor "categorizacao").
 * As categorias são decididas antes de abrir a transação, para a chamada à IA (até 10s) não segurar conexão
 * nem lock do banco. Depois, numa transação curta, marca o evento como processado e atualiza os lançamentos,
 * sem nunca sobrescrever uma categoria escolhida pelo usuário.
 */
@Service
public class CategorizacaoService {

	static final String CONSUMIDOR = "categorizacao";
	private static final Logger log = LoggerFactory.getLogger(CategorizacaoService.class);

	private final EventoProcessadoRepository eventoProcessadoRepository;
	private final LancamentoRepository lancamentoRepository;
	private final CategorizadorTransacao categorizador;
	private final TransactionTemplate transactionTemplate;
	private final Clock clock;

	public CategorizacaoService(EventoProcessadoRepository eventoProcessadoRepository,
			LancamentoRepository lancamentoRepository, CategorizadorTransacao categorizador,
			PlatformTransactionManager transactionManager, Clock clock) {
		this.eventoProcessadoRepository = eventoProcessadoRepository;
		this.lancamentoRepository = lancamentoRepository;
		this.categorizador = categorizador;
		this.transactionTemplate = new TransactionTemplate(transactionManager);
		this.clock = clock;
	}

	public void processar(TransacaoConcluidaEvento evento) {
		EventoProcessadoId id = new EventoProcessadoId(evento.eventoId(), CONSUMIDOR);
		if (eventoProcessadoRepository.existsById(id)) {
			log.info("Evento {} já categorizado; ignorado", evento.eventoId());
			return;
		}

		Map<UUID, Resultado> decisoes = new LinkedHashMap<>();
		for (LancamentoEvento lancamento : evento.lancamentos()) {
			decisoes.put(lancamento.lancamentoId(), decidir(evento, lancamento));
		}

		transactionTemplate.executeWithoutResult(tx -> {
			EventoProcessado processado = new EventoProcessado();
			processado.setId(id);
			processado.setProcessadoEm(OffsetDateTime.now(clock));
			eventoProcessadoRepository.saveAndFlush(processado);

			decisoes.forEach((lancamentoId, decisao) -> lancamentoRepository.findComLockById(lancamentoId)
					.filter(l -> l.getCategoriaOrigem() != CategoriaOrigem.USUARIO)
					.ifPresent(l -> {
						l.setCategoria(decisao.categoria());
						l.setCategoriaOrigem(decisao.origem());
						l.setAtualizadoEm(OffsetDateTime.now(clock));
					}));
		});
	}

	private Resultado decidir(TransacaoConcluidaEvento evento, LancamentoEvento lancamento) {
		if (lancamento.tipo() == TipoLancamento.CREDITO) {
			return new Resultado(Categoria.RECEITA, CategoriaOrigem.REGRA);
		}
		if (lancamento.tipoMovimento() == TipoMovimento.SAQUE) {
			return new Resultado(Categoria.SAQUE, CategoriaOrigem.REGRA);
		}
		if (evento.descricao() == null || evento.descricao().isBlank()) {
			return new Resultado(Categoria.OUTROS, CategoriaOrigem.REGRA);
		}
		return categorizador.categorizar(evento.descricao(), evento.valor());
	}

}
