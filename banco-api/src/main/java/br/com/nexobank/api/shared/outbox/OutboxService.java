package br.com.nexobank.api.shared.outbox;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import tools.jackson.databind.json.JsonMapper;

/**
 * Transactional Outbox (seção 7.3): o evento é gravado na mesma transação da operação de negócio.
 * Se a operação for desfeita, o evento também é; se for confirmada, o evento fica garantido no banco
 * e o {@link OutboxPublisher} o publica depois. A aplicação nunca publica no RabbitMQ dentro da transação.
 */
@Service
public class OutboxService {

	private final OutboxRepository outboxRepository;
	private final JsonMapper jsonMapper;
	private final Clock clock;

	public OutboxService(OutboxRepository outboxRepository, JsonMapper jsonMapper, Clock clock) {
		this.outboxRepository = outboxRepository;
		this.jsonMapper = jsonMapper;
		this.clock = clock;
	}

	/** Exige uma transação aberta: o evento só pode existir junto com a operação que o gerou. */
	@Transactional(propagation = Propagation.MANDATORY)
	public void registrar(UUID eventoId, String tipo, String routingKey, Object evento) {
		OutboxEvento outbox = new OutboxEvento();
		outbox.setId(eventoId);
		outbox.setTipo(tipo);
		outbox.setRoutingKey(routingKey);
		outbox.setPayload(jsonMapper.writeValueAsString(evento));
		outbox.setCriadoEm(OffsetDateTime.now(clock));
		outbox.setTentativas(0);
		outboxRepository.save(outbox);
	}

}
