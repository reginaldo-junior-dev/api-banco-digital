package br.com.nexobank.worker.notificacao.listener;

import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import br.com.nexobank.worker.config.RabbitConfig;
import br.com.nexobank.worker.notificacao.dto.TransacaoConcluidaEvento;
import br.com.nexobank.worker.notificacao.service.NotificacaoService;

/**
 * Consome a fila notificacao.transacao-concluida. Se o processamento lançar exceção, o Spring AMQP tenta de
 * novo (1s, 2s, 4s); esgotadas as tentativas, a mensagem é rejeitada sem requeue e vai para a DLQ.
 */
@Component
public class TransacaoConcluidaListener {

	private final NotificacaoService notificacaoService;

	public TransacaoConcluidaListener(NotificacaoService notificacaoService) {
		this.notificacaoService = notificacaoService;
	}

	@RabbitListener(queues = RabbitConfig.FILA_NOTIFICACAO)
	public void receber(TransacaoConcluidaEvento evento) {
		notificacaoService.processar(evento);
	}

}
