package br.com.nexobank.api.shared.outbox;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.core.RabbitAdmin;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.rabbitmq.RabbitMQContainer;

import com.jayway.jsonpath.JsonPath;

import br.com.nexobank.api.IntegrationTest;
import br.com.nexobank.api.config.RabbitConfig;

class OutboxTest extends IntegrationTest {

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@Autowired
	private RabbitAdmin rabbitAdmin;

	@Autowired
	private RabbitTemplate rabbitTemplate;

	@Autowired
	private RabbitMQContainer rabbitContainer;

	private Queue filaDeTeste;

	@BeforeEach
	void criarFilaDeTeste() {
		// Fila temporária ligada à mesma routing key, para ler as mensagens sem disputar as filas reais.
		// Não é auto-delete: o receive com timeout cancela o consumidor, o que apagaria uma fila auto-delete.
		filaDeTeste = new Queue("teste.outbox." + UUID.randomUUID(), false, false, false);
		rabbitAdmin.declareQueue(filaDeTeste);
		rabbitAdmin.declareBinding(BindingBuilder.bind(filaDeTeste)
				.to(new TopicExchange(RabbitConfig.EXCHANGE_EVENTOS))
				.with(RabbitConfig.ROUTING_TRANSACAO_CONCLUIDA));
	}

	@AfterEach
	void apagarFilaDeTeste() {
		rabbitAdmin.deleteQueue(filaDeTeste.getName());
	}

	@Test
	void depositoGravaUmEventoComOContratoDoEvento() throws Exception {
		Cliente cliente = novoCliente("Ana Outbox Silva");
		String transacaoId = idDaTransacao(depositar(cliente, "150.00").andReturn().getResponse()
				.getContentAsString());

		List<Map<String, Object>> eventos = eventosDaTransacao(transacaoId);
		assertThat(eventos).hasSize(1);
		Map<String, Object> evento = eventos.getFirst();
		assertThat(evento.get("tipo")).isEqualTo("TRANSACAO_CONCLUIDA");
		assertThat(evento.get("routing_key")).isEqualTo("transacao.concluida");

		String payload = evento.get("payload").toString();
		assertThat((String) JsonPath.read(payload, "$.eventoId")).isEqualTo(evento.get("id").toString());
		assertThat((String) JsonPath.read(payload, "$.tipo")).isEqualTo("TRANSACAO_CONCLUIDA");
		assertThat((String) JsonPath.read(payload, "$.natureza")).isEqualTo("DEPOSITO");
		assertThat((Double) JsonPath.read(payload, "$.valor")).isEqualTo(150.00);
		assertThat((List<?>) JsonPath.read(payload, "$.lancamentos")).hasSize(1);
		assertThat((String) JsonPath.read(payload, "$.lancamentos[0].tipo")).isEqualTo("CREDITO");
		assertThat((String) JsonPath.read(payload, "$.lancamentos[0].tipoMovimento")).isEqualTo("DEPOSITO");
		assertThat((String) JsonPath.read(payload, "$.lancamentos[0].titularNome")).isEqualTo("Ana Outbox Silva");
		assertThat((String) JsonPath.read(payload, "$.lancamentos[0].titularEmail")).isEqualTo(cliente.email());
		assertThat((Double) JsonPath.read(payload, "$.lancamentos[0].saldoApos")).isEqualTo(150.00);
		assertThat((String) JsonPath.read(payload, "$.ocorridoEm")).endsWith("Z");
	}

	@Test
	void saqueGravaUmEventoEPixGravaUmEventoComDoisLancamentos() throws Exception {
		Cliente origem = novoCliente("Beto Origem");
		Cliente destino = novoCliente("Carla Destino");
		depositar(origem, "500.00").andExpect(status().isCreated());
		String chave = criarChaveEmail(destino);

		String saque = mockMvc.perform(post("/api/v1/saques").header(HttpHeaders.AUTHORIZATION, origem.bearer())
						.header("Idempotency-Key", UUID.randomUUID().toString())
						.contentType(MediaType.APPLICATION_JSON).content("{ \"valor\": 20.00 }"))
				.andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
		assertThat(eventosDaTransacao(idDaTransacao(saque))).hasSize(1);

		String pix = pix(origem, chave, "50.00").andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString();
		List<Map<String, Object>> eventos = eventosDaTransacao(idDaTransacao(pix));
		assertThat(eventos).hasSize(1);
		String payload = eventos.getFirst().get("payload").toString();
		assertThat((List<String>) JsonPath.read(payload, "$.lancamentos[*].tipoMovimento"))
				.containsExactly("PIX_ENVIADO", "PIX_RECEBIDO");
		assertThat((List<String>) JsonPath.read(payload, "$.lancamentos[*].titularEmail"))
				.containsExactly(origem.email(), destino.email());
	}

	@Test
	void operacaoRepetidaPelaIdempotenciaNaoGeraNovoEvento() throws Exception {
		Cliente cliente = novoCliente("Davi Repetido");
		String chave = UUID.randomUUID().toString();
		String primeira = deposito(cliente, chave).andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString();
		deposito(cliente, chave).andExpect(status().isCreated());

		assertThat(eventosDaTransacao(idDaTransacao(primeira))).hasSize(1);
	}

	@Test
	void erroNaOperacaoNaoGravaEvento() throws Exception {
		Cliente cliente = novoCliente("Eva Sem Saldo");
		Integer antes = jdbcTemplate.queryForObject("select count(*) from outbox_evento", Integer.class);

		mockMvc.perform(post("/api/v1/saques").header(HttpHeaders.AUTHORIZATION, cliente.bearer())
						.header("Idempotency-Key", UUID.randomUUID().toString())
						.contentType(MediaType.APPLICATION_JSON).content("{ \"valor\": 20.00 }"))
				.andExpect(status().is(422));

		assertThat(jdbcTemplate.queryForObject("select count(*) from outbox_evento", Integer.class))
				.isEqualTo(antes);
	}

	@Test
	void publisherMarcaPublicadoEAMensagemChegaNoRabbit() throws Exception {
		Cliente cliente = novoCliente("Fabio Publicado");
		String transacaoId = idDaTransacao(depositar(cliente, "75.00").andReturn().getResponse()
				.getContentAsString());
		String eventoId = eventosDaTransacao(transacaoId).getFirst().get("id").toString();

		await().atMost(Duration.ofSeconds(15)).until(() -> publicadoEm(eventoId) != null);

		Message mensagem = receberEvento(eventoId, Duration.ofSeconds(10));
		assertThat(mensagem).isNotNull();
		assertThat(mensagem.getMessageProperties().getContentType()).isEqualTo("application/json");
		String corpo = new String(mensagem.getBody(), StandardCharsets.UTF_8);
		assertThat((String) JsonPath.read(corpo, "$.transacaoId")).isEqualTo(transacaoId);
	}

	@Test
	void comORabbitForaDoArOEventoFicaPendenteEEhPublicadoQuandoEleVolta() throws Exception {
		Cliente cliente = novoCliente("Gabi Resiliente");
		// Garante uma publicação antes de pausar (conexão e canal já abertos e em cache).
		String antes = eventosDaTransacao(idDaTransacao(depositar(cliente, "10.00").andReturn().getResponse()
				.getContentAsString())).getFirst().get("id").toString();
		await().atMost(Duration.ofSeconds(15)).until(() -> publicadoEm(antes) != null);

		var docker = DockerClientFactory.instance().client();
		docker.pauseContainerCmd(rabbitContainer.getContainerId()).exec();
		String eventoId;
		try {
			eventoId = eventosDaTransacao(idDaTransacao(depositar(cliente, "20.00").andReturn().getResponse()
					.getContentAsString())).getFirst().get("id").toString();

			// O publisher tenta, não recebe a confirmação e mantém o evento pendente.
			String id = eventoId;
			await().atMost(Duration.ofSeconds(30)).until(() -> tentativas(id) >= 1);
			assertThat(publicadoEm(eventoId)).isNull();
		} finally {
			docker.unpauseContainerCmd(rabbitContainer.getContainerId()).exec();
		}

		String id = eventoId;
		await().atMost(Duration.ofSeconds(60)).until(() -> publicadoEm(id) != null);
		assertThat(receberEvento(eventoId, Duration.ofSeconds(10))).isNotNull();
	}

	private org.springframework.test.web.servlet.ResultActions deposito(Cliente cliente, String chave)
			throws Exception {
		return mockMvc.perform(post("/api/v1/depositos").header(HttpHeaders.AUTHORIZATION, cliente.bearer())
				.header("Idempotency-Key", chave)
				.contentType(MediaType.APPLICATION_JSON).content("{ \"valor\": 33.00 }"));
	}

	private List<Map<String, Object>> eventosDaTransacao(String transacaoId) {
		return jdbcTemplate.queryForList("""
				select id, tipo, routing_key, payload::text as payload from outbox_evento
				where payload ->> 'transacaoId' = ?
				""", transacaoId);
	}

	private Object publicadoEm(String eventoId) {
		return jdbcTemplate.queryForObject("select publicado_em from outbox_evento where id = ?::uuid",
				Object.class, eventoId);
	}

	private int tentativas(String eventoId) {
		return jdbcTemplate.queryForObject("select tentativas from outbox_evento where id = ?::uuid",
				Integer.class, eventoId);
	}

	/** Lê a fila de teste até achar a mensagem com o messageId do evento. */
	private Message receberEvento(String eventoId, Duration espera) {
		long limite = System.nanoTime() + espera.toNanos();
		while (System.nanoTime() < limite) {
			Message mensagem = rabbitTemplate.receive(filaDeTeste.getName(), 1000);
			if (mensagem != null && eventoId.equals(mensagem.getMessageProperties().getMessageId())) {
				return mensagem;
			}
		}
		return null;
	}

	private static String idDaTransacao(String resposta) {
		return JsonPath.read(resposta, "$.id");
	}

}
