package br.com.nexobank.api.shared.outbox;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.concurrent.TimeUnit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import br.com.nexobank.api.config.RabbitConfig;

/**
 * Publica no RabbitMQ os eventos gravados na outbox (seção 7.3).
 *
 * <p>A cada ciclo, pega até 50 pendentes com FOR UPDATE SKIP LOCKED, publica um a um com publisher confirms
 * (só considera publicado quando o broker confirma o recebimento) e marca {@code publicado_em}. Na primeira
 * falha (broker fora, nack ou timeout), incrementa {@code tentativas} daquele evento e encerra o ciclo: o próximo
 * ciclo recomeça do mais antigo, mantendo a ordem e sem acumular timeouts com o broker fora.
 *
 * <p>A garantia é "pelo menos uma vez": se o broker receber a mensagem mas a confirmação se perder, o evento é
 * publicado de novo. Por isso os consumidores são idempotentes (tabela evento_processado).
 */
@Component
public class OutboxPublisher {

	private static final Logger log = LoggerFactory.getLogger(OutboxPublisher.class);
	private static final long TIMEOUT_CONFIRMACAO_SEGUNDOS = 5;

	private final OutboxRepository outboxRepository;
	private final RabbitTemplate rabbitTemplate;
	private final Clock clock;

	public OutboxPublisher(OutboxRepository outboxRepository, RabbitTemplate rabbitTemplate, Clock clock) {
		this.outboxRepository = outboxRepository;
		this.rabbitTemplate = rabbitTemplate;
		this.clock = clock;
	}

	@Scheduled(fixedDelay = 2000)
	@Transactional
	public void publicarPendentes() {
		List<OutboxEvento> pendentes = outboxRepository.buscarPendentesParaPublicar();
		for (OutboxEvento evento : pendentes) {
			if (!publicar(evento)) {
				evento.setTentativas(evento.getTentativas() + 1);
				return;
			}
			evento.setPublicadoEm(OffsetDateTime.now(clock));
		}
	}

	private boolean publicar(OutboxEvento evento) {
		Message mensagem = MessageBuilder.withBody(evento.getPayload().getBytes(StandardCharsets.UTF_8))
				.setContentType(MessageProperties.CONTENT_TYPE_JSON)
				.setContentEncoding(StandardCharsets.UTF_8.name())
				.setMessageId(evento.getId().toString())
				.setType(evento.getTipo())
				.build();
		CorrelationData correlacao = new CorrelationData(evento.getId().toString());
		try {
			rabbitTemplate.send(RabbitConfig.EXCHANGE_EVENTOS, evento.getRoutingKey(), mensagem, correlacao);
			CorrelationData.Confirm confirmacao = correlacao.getFuture().get(TIMEOUT_CONFIRMACAO_SEGUNDOS,
					TimeUnit.SECONDS);
			if (!confirmacao.ack()) {
				log.warn("Broker recusou o evento {} da outbox: {}", evento.getId(), confirmacao.reason());
			}
			return confirmacao.ack();
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			return false;
		} catch (Exception e) {
			log.warn("Falha ao publicar o evento {} da outbox (tentativa {}): {}", evento.getId(),
					evento.getTentativas() + 1, e.toString());
			return false;
		}
	}

}
