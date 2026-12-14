package br.com.nexobank.api.categorizacao.listener;

import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import br.com.nexobank.api.categorizacao.service.CategorizacaoService;
import br.com.nexobank.api.config.RabbitConfig;
import br.com.nexobank.api.transacao.dto.TransacaoConcluidaEvento;

/**
 * Consome a fila categorizacao.transacao-concluida. Se o processamento lançar exceção, o Spring AMQP tenta de
 * novo (1s, 2s, 4s); esgotadas as tentativas, a mensagem é rejeitada sem requeue e vai para a DLQ.
 */
@Component
public class CategorizacaoListener {

	private final CategorizacaoService categorizacaoService;

	public CategorizacaoListener(CategorizacaoService categorizacaoService) {
		this.categorizacaoService = categorizacaoService;
	}

	@RabbitListener(queues = RabbitConfig.FILA_CATEGORIZACAO)
	public void receber(TransacaoConcluidaEvento evento) {
		categorizacaoService.processar(evento);
	}

}
