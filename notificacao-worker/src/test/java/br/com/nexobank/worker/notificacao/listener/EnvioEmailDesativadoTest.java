package br.com.nexobank.worker.notificacao.listener;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.time.Duration;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Import;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import br.com.nexobank.worker.TestcontainersConfiguration;
import br.com.nexobank.worker.config.RabbitConfig;
import br.com.nexobank.worker.notificacao.repository.NotificacaoRepository;

/** Com nexo.notificacao.envio-email=false o worker só grava a notificação e registra no log (seção 8.5). */
@SpringBootTest(properties = { "nexo.notificacao.envio-email=false",
		// O JavaMailSender é um mock: sem o JavaMailSenderImpl real, o health de e-mail não tem o que checar.
		"management.health.mail.enabled=false" })
@Import(TestcontainersConfiguration.class)
@ExtendWith(OutputCaptureExtension.class)
class EnvioEmailDesativadoTest {

	@Autowired
	private RabbitTemplate rabbitTemplate;

	@Autowired
	private NotificacaoRepository notificacaoRepository;

	@MockitoBean
	private JavaMailSender mailSender;

	@Test
	void gravaANotificacaoSemChamarOJavaMailSender(CapturedOutput saida) {
		UUID eventoId = UUID.randomUUID();

		rabbitTemplate.send(RabbitConfig.EXCHANGE_EVENTOS, RabbitConfig.ROUTING_TRANSACAO_CONCLUIDA,
				EventosDeTeste.json(EventosDeTeste.pix(eventoId, "x@teste.com", "y@teste.com")));

		await().atMost(Duration.ofSeconds(10)).until(() -> notificacaoRepository.findByEventoId(eventoId).size() == 2);
		verify(mailSender, never()).send(any(SimpleMailMessage.class));
		assertThat(saida.getOut()).contains("Notificação registrada (envio de e-mail desativado)");
	}

}
