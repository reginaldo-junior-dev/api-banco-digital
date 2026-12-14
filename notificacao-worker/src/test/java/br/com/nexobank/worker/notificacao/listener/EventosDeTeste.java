package br.com.nexobank.worker.notificacao.listener;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageProperties;

/** JSON de eventos no formato publicado pela banco-api (seção 8.2). */
final class EventosDeTeste {

	private EventosDeTeste() {
	}

	static String pix(UUID eventoId, String emailOrigem, String emailDestino) {
		return """
				{
				  "eventoId": "%s", "tipo": "TRANSACAO_CONCLUIDA", "ocorridoEm": "2026-12-14T15:00:00Z",
				  "transacaoId": "%s", "natureza": "PIX", "valor": 50.00, "descricao": "Almoço",
				  "lancamentos": [
				    { "lancamentoId": "%s", "contaId": "%s", "tipo": "DEBITO", "tipoMovimento": "PIX_ENVIADO",
				      "titularNome": "Reginaldo Junior", "titularEmail": "%s", "saldoApos": 950.00 },
				    { "lancamentoId": "%s", "contaId": "%s", "tipo": "CREDITO", "tipoMovimento": "PIX_RECEBIDO",
				      "titularNome": "Fulano Beltrano", "titularEmail": "%s", "saldoApos": 50.00 }
				  ]
				}
				""".formatted(eventoId, UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), emailOrigem,
				UUID.randomUUID(), UUID.randomUUID(), emailDestino);
	}

	static Message json(String corpo) {
		return MessageBuilder.withBody(corpo.getBytes(StandardCharsets.UTF_8))
				.setContentType(MessageProperties.CONTENT_TYPE_JSON)
				.setContentEncoding(StandardCharsets.UTF_8.name())
				.build();
	}

}
