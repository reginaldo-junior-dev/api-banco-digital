package br.com.nexobank.api.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.rabbit.core.RabbitAdmin;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;

import br.com.nexobank.api.IntegrationTest;

class RabbitTopologiaTest extends IntegrationTest {

	@Autowired
	private RabbitAdmin rabbitAdmin;

	@Autowired
	private RabbitTemplate rabbitTemplate;

	@ParameterizedTest
	@ValueSource(strings = { "notificacao.transacao-concluida", "categorizacao.transacao-concluida",
			"notificacao.transacao-concluida.dlq", "categorizacao.transacao-concluida.dlq" })
	void filaExiste(String fila) {
		assertThat(rabbitAdmin.getQueueInfo(fila)).isNotNull();
	}

	@ParameterizedTest
	@ValueSource(strings = { "notificacao.transacao-concluida", "categorizacao.transacao-concluida" })
	void dlxEntregaNaDlqDaFilaDeOrigem(String fila) {
		rabbitAdmin.purgeQueue(fila + ".dlq");
		Message mensagem = MessageBuilder.withBody("teste".getBytes(StandardCharsets.UTF_8)).build();

		rabbitTemplate.send(RabbitConfig.EXCHANGE_DLX, fila, mensagem);

		Message recebida = rabbitTemplate.receive(fila + ".dlq", 5000);
		assertThat(recebida).isNotNull();
		assertThat(new String(recebida.getBody(), StandardCharsets.UTF_8)).isEqualTo("teste");
	}

}
