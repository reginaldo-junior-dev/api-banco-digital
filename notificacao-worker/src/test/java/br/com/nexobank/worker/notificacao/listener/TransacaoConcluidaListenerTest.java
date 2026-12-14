package br.com.nexobank.worker.notificacao.listener;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.core.RabbitAdmin;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import br.com.nexobank.worker.TestcontainersConfiguration;
import br.com.nexobank.worker.config.RabbitConfig;
import br.com.nexobank.worker.notificacao.model.Notificacao;
import br.com.nexobank.worker.notificacao.repository.NotificacaoRepository;

@SpringBootTest(properties = {
		// O JavaMailSender é um mock: sem o JavaMailSenderImpl real, o health de e-mail não tem o que checar.
		"management.health.mail.enabled=false" })
@Import(TestcontainersConfiguration.class)
class TransacaoConcluidaListenerTest {

	@Autowired
	private RabbitTemplate rabbitTemplate;

	@Autowired
	private RabbitAdmin rabbitAdmin;

	@Autowired
	private NotificacaoRepository notificacaoRepository;

	@MockitoBean
	private JavaMailSender mailSender;

	@Test
	void eventoDePixEnviaDoisEmailsEGravaDuasNotificacoes() {
		UUID eventoId = UUID.randomUUID();

		publicar(EventosDeTeste.pix(eventoId, "origem@teste.com", "destino@teste.com"));

		ArgumentCaptor<SimpleMailMessage> emails = ArgumentCaptor.forClass(SimpleMailMessage.class);
		verify(mailSender, timeout(10_000).times(2)).send(emails.capture());
		assertThat(emails.getAllValues())
				.extracting(e -> e.getTo()[0], SimpleMailMessage::getSubject)
				.containsExactlyInAnyOrder(
						org.assertj.core.groups.Tuple.tuple("origem@teste.com", "Pix de R$ 50,00 enviado"),
						org.assertj.core.groups.Tuple.tuple("destino@teste.com", "Você recebeu um Pix de R$ 50,00"));
		SimpleMailMessage enviado = emails.getAllValues().stream()
				.filter(e -> e.getTo()[0].equals("origem@teste.com")).findFirst().orElseThrow();
		assertThat(enviado.getFrom()).isEqualTo("Nexo Bank <nao-responda@nexobank.dev>");
		assertThat(enviado.getText())
				.contains("Valor: R$ 50,00")
				.contains("Data/hora: 14/12/2026 12:00")
				.contains("Descrição: Almoço")
				.contains("Saldo após a operação: R$ 950,00");

		await().atMost(Duration.ofSeconds(5)).until(() -> notificacaoRepository.findByEventoId(eventoId).size() == 2);
		List<Notificacao> notificacoes = notificacaoRepository.findByEventoId(eventoId);
		assertThat(notificacoes).extracting(Notificacao::getDestinatarioEmail)
				.containsExactlyInAnyOrder("origem@teste.com", "destino@teste.com");
	}

	@Test
	void eventoRepetidoNaoEnviaDeNovo() {
		UUID eventoId = UUID.randomUUID();
		String evento = EventosDeTeste.pix(eventoId, "a@teste.com", "b@teste.com");
		publicar(evento);
		verify(mailSender, timeout(10_000).times(2)).send(any(SimpleMailMessage.class));

		publicar(evento);

		// Espera a fila esvaziar (a mensagem repetida foi consumida) e confere que nada novo foi enviado.
		await().atMost(Duration.ofSeconds(10))
				.until(() -> rabbitAdmin.getQueueInfo(RabbitConfig.FILA_NOTIFICACAO).getMessageCount() == 0);
		await().during(Duration.ofSeconds(2)).atMost(Duration.ofSeconds(5))
				.untilAsserted(() -> verify(mailSender, times(2)).send(any(SimpleMailMessage.class)));
		assertThat(notificacaoRepository.findByEventoId(eventoId)).hasSize(2);
	}

	@Test
	void mensagemInvalidaVaiParaADlqDepoisDasTentativas() {
		String dlq = RabbitConfig.FILA_NOTIFICACAO + ".dlq";
		rabbitAdmin.purgeQueue(dlq);
		String invalida = "{ \"eventoId\": \"isto nao e um json valido";

		publicar(invalida);

		// 1 execução + 3 retentativas (1s, 2s e 4s) antes de ir para a DLQ.
		Message morta = await().atMost(Duration.ofSeconds(30)).until(() -> rabbitTemplate.receive(dlq),
				m -> m != null);
		assertThat(new String(morta.getBody(), StandardCharsets.UTF_8)).isEqualTo(invalida);
		verify(mailSender, never()).send(any(SimpleMailMessage.class));
	}

	private void publicar(String json) {
		rabbitTemplate.send(RabbitConfig.EXCHANGE_EVENTOS, RabbitConfig.ROUTING_TRANSACAO_CONCLUIDA,
				EventosDeTeste.json(json));
	}

}
