package br.com.nexobank.worker.notificacao.service;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.nexobank.worker.notificacao.dto.TransacaoConcluidaEvento;
import br.com.nexobank.worker.notificacao.dto.TransacaoConcluidaEvento.LancamentoEvento;
import br.com.nexobank.worker.notificacao.model.EventoProcessado;
import br.com.nexobank.worker.notificacao.model.EventoProcessadoId;
import br.com.nexobank.worker.notificacao.model.Notificacao;
import br.com.nexobank.worker.notificacao.repository.EventoProcessadoRepository;
import br.com.nexobank.worker.notificacao.repository.NotificacaoRepository;
import br.com.nexobank.worker.notificacao.service.EnvioEmail.Mensagem;

/**
 * Processa o evento TRANSACAO_CONCLUIDA: 1 e-mail por lançamento.
 *
 * <p>Idempotência: o RabbitMQ entrega "pelo menos uma vez" (o mesmo evento pode chegar de novo). Um evento já
 * registrado em evento_processado é ignorado (ack sem enviar). Numa retentativa depois de falha parcial, os
 * lançamentos que já têm notificação gravada também são pulados.
 */
@Service
public class NotificacaoService {

	static final String CONSUMIDOR = "notificacao";
	private static final Logger log = LoggerFactory.getLogger(NotificacaoService.class);

	private final EventoProcessadoRepository eventoProcessadoRepository;
	private final NotificacaoRepository notificacaoRepository;
	private final EnvioEmail envioEmail;
	private final Clock clock;

	public NotificacaoService(EventoProcessadoRepository eventoProcessadoRepository,
			NotificacaoRepository notificacaoRepository, EnvioEmail envioEmail, Clock clock) {
		this.eventoProcessadoRepository = eventoProcessadoRepository;
		this.notificacaoRepository = notificacaoRepository;
		this.envioEmail = envioEmail;
		this.clock = clock;
	}

	@Transactional
	public void processar(TransacaoConcluidaEvento evento) {
		EventoProcessadoId id = new EventoProcessadoId(evento.eventoId(), CONSUMIDOR);
		if (eventoProcessadoRepository.existsById(id)) {
			log.info("Evento {} já processado; ignorado", evento.eventoId());
			return;
		}

		for (LancamentoEvento lancamento : evento.lancamentos()) {
			if (notificacaoRepository.existsByEventoIdAndLancamentoId(evento.eventoId(), lancamento.lancamentoId())) {
				continue;
			}
			Mensagem mensagem = envioEmail.montar(evento, lancamento);
			envioEmail.enviar(mensagem);
			notificacaoRepository.save(notificacao(evento, lancamento, mensagem));
		}

		EventoProcessado processado = new EventoProcessado();
		processado.setId(id);
		processado.setProcessadoEm(OffsetDateTime.now(clock));
		eventoProcessadoRepository.saveAndFlush(processado);
	}

	private Notificacao notificacao(TransacaoConcluidaEvento evento, LancamentoEvento lancamento,
			Mensagem mensagem) {
		Notificacao notificacao = new Notificacao();
		notificacao.setId(UUID.randomUUID());
		notificacao.setEventoId(evento.eventoId());
		notificacao.setLancamentoId(lancamento.lancamentoId());
		notificacao.setDestinatarioEmail(mensagem.destinatario());
		notificacao.setAssunto(mensagem.assunto());
		notificacao.setCorpo(mensagem.corpo());
		notificacao.setEnviadaEm(OffsetDateTime.now(clock));
		return notificacao;
	}

}
