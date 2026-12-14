package br.com.nexobank.api.categorizacao;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitAdmin;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;

import com.jayway.jsonpath.JsonPath;

import br.com.nexobank.api.IntegrationTest;
import br.com.nexobank.api.categorizacao.service.CategorizacaoService;
import br.com.nexobank.api.config.RabbitConfig;
import br.com.nexobank.api.conta.repository.ContaRepository;
import br.com.nexobank.api.transacao.dto.TransacaoConcluidaEvento;
import br.com.nexobank.api.transacao.model.Categoria;
import br.com.nexobank.api.transacao.model.CategoriaOrigem;
import br.com.nexobank.api.transacao.model.Lancamento;
import br.com.nexobank.api.transacao.model.TipoMovimento;
import br.com.nexobank.api.transacao.repository.LancamentoRepository;
import tools.jackson.databind.json.JsonMapper;

/** Tabela da seção 8.3. Nos testes a IA está desligada: o categorizador é o CategorizadorPorRegra. */
class CategorizacaoTest extends IntegrationTest {

	@Autowired
	private ContaRepository contaRepository;

	@Autowired
	private LancamentoRepository lancamentoRepository;

	@Autowired
	private CategorizacaoService categorizacaoService;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@Autowired
	private JsonMapper jsonMapper;

	@Autowired
	private RabbitTemplate rabbitTemplate;

	@Autowired
	private RabbitAdmin rabbitAdmin;

	@Test
	void depositoViraReceitaPorRegra() throws Exception {
		Cliente cliente = novoCliente("Ana Categoria");
		depositar(cliente, "100.00");

		Lancamento deposito = aguardarCategorizado(cliente, TipoMovimento.DEPOSITO);
		assertThat(deposito.getCategoria()).isEqualTo(Categoria.RECEITA);
		assertThat(deposito.getCategoriaOrigem()).isEqualTo(CategoriaOrigem.REGRA);
	}

	@Test
	void saqueViraSaquePorRegra() throws Exception {
		Cliente cliente = novoCliente("Beto Categoria");
		depositar(cliente, "100.00");
		mockMvc.perform(post("/api/v1/saques").header(HttpHeaders.AUTHORIZATION, cliente.bearer())
				.header("Idempotency-Key", UUID.randomUUID().toString())
				.contentType(MediaType.APPLICATION_JSON).content("{ \"valor\": 30.00 }"))
				.andExpect(status().isCreated());

		Lancamento saque = aguardarCategorizado(cliente, TipoMovimento.SAQUE);
		assertThat(saque.getCategoria()).isEqualTo(Categoria.SAQUE);
		assertThat(saque.getCategoriaOrigem()).isEqualTo(CategoriaOrigem.REGRA);
	}

	@Test
	void pixEnviadoComDescricaoUsaOCategorizadorEPixRecebidoViraReceita() throws Exception {
		Cliente origem = novoCliente("Caio Categoria");
		Cliente destino = novoCliente("Duda Categoria");
		depositar(origem, "100.00");
		String chave = criarChaveEmail(destino);
		pixComDescricao(origem, chave, "Almoço no restaurante");

		Lancamento enviado = aguardarCategorizado(origem, TipoMovimento.PIX_ENVIADO);
		assertThat(enviado.getCategoria()).isEqualTo(Categoria.ALIMENTACAO);
		assertThat(enviado.getCategoriaOrigem()).isEqualTo(CategoriaOrigem.REGRA);

		Lancamento recebido = aguardarCategorizado(destino, TipoMovimento.PIX_RECEBIDO);
		assertThat(recebido.getCategoria()).isEqualTo(Categoria.RECEITA);
		assertThat(recebido.getCategoriaOrigem()).isEqualTo(CategoriaOrigem.REGRA);
	}

	@Test
	void pixEnviadoSemDescricaoViraOutrosPorRegra() throws Exception {
		Cliente origem = novoCliente("Edu Categoria");
		String chave = criarChaveEmail(novoCliente("Fabi Categoria"));
		depositar(origem, "100.00");
		pix(origem, chave, "10.00").andExpect(status().isCreated());

		Lancamento enviado = aguardarCategorizado(origem, TipoMovimento.PIX_ENVIADO);
		assertThat(enviado.getCategoria()).isEqualTo(Categoria.OUTROS);
		assertThat(enviado.getCategoriaOrigem()).isEqualTo(CategoriaOrigem.REGRA);
	}

	@Test
	void eventoRepetidoNaoEhProcessadoDeNovo() throws Exception {
		Cliente cliente = novoCliente("Gil Repetido");
		String transacaoId = JsonPath.read(depositar(cliente, "100.00").andReturn().getResponse()
				.getContentAsString(), "$.id");
		Lancamento deposito = aguardarCategorizado(cliente, TipoMovimento.DEPOSITO);
		// Simula uma mudança posterior: se o evento fosse processado de novo, voltaria para RECEITA.
		jdbcTemplate.update("update lancamento set categoria = 'LAZER', categoria_origem = 'IA' where id = ?",
				deposito.getId());

		categorizacaoService.processar(evento(transacaoId));

		Lancamento depois = lancamentoRepository.findById(deposito.getId()).orElseThrow();
		assertThat(depois.getCategoria()).isEqualTo(Categoria.LAZER);
	}

	@Test
	void categoriaDoUsuarioNaoEhSobrescrita() throws Exception {
		Cliente origem = novoCliente("Hana Usuario");
		String chave = criarChaveEmail(novoCliente("Ivo Usuario"));
		depositar(origem, "100.00");
		String transacaoId = JsonPath.read(pixComDescricao(origem, chave, "Almoço").andReturn().getResponse()
				.getContentAsString(), "$.id");
		Lancamento enviado = aguardarCategorizado(origem, TipoMovimento.PIX_ENVIADO);

		mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
						.patch("/api/v1/contas/me/extrato/" + enviado.getId() + "/categoria")
						.header(HttpHeaders.AUTHORIZATION, origem.bearer())
						.contentType(MediaType.APPLICATION_JSON).content("{ \"categoria\": \"LAZER\" }"))
				.andExpect(status().isOk());

		// O mesmo conteúdo chega de novo como um evento novo (outro eventoId): a categoria do usuário fica.
		TransacaoConcluidaEvento original = evento(transacaoId);
		categorizacaoService.processar(new TransacaoConcluidaEvento(UUID.randomUUID(), original.tipo(),
				original.ocorridoEm(), original.transacaoId(), original.natureza(), original.valor(),
				original.descricao(), original.lancamentos()));

		Lancamento depois = lancamentoRepository.findById(enviado.getId()).orElseThrow();
		assertThat(depois.getCategoria()).isEqualTo(Categoria.LAZER);
		assertThat(depois.getCategoriaOrigem()).isEqualTo(CategoriaOrigem.USUARIO);
	}

	@Test
	void mensagemInvalidaVaiParaADlqDepoisDasTentativas() {
		String dlq = RabbitConfig.FILA_CATEGORIZACAO + ".dlq";
		rabbitAdmin.purgeQueue(dlq);
		String invalida = "{ \"eventoId\": \"nao e um json valido";
		Message mensagem = MessageBuilder.withBody(invalida.getBytes(StandardCharsets.UTF_8))
				.setContentType(MessageProperties.CONTENT_TYPE_JSON).build();

		rabbitTemplate.send("", RabbitConfig.FILA_CATEGORIZACAO, mensagem);

		Message morta = await().atMost(Duration.ofSeconds(30)).until(() -> rabbitTemplate.receive(dlq),
				m -> m != null);
		assertThat(new String(morta.getBody(), StandardCharsets.UTF_8)).isEqualTo(invalida);
	}

	private org.springframework.test.web.servlet.ResultActions pixComDescricao(Cliente origem, String chave,
			String descricao) throws Exception {
		return mockMvc.perform(post("/api/v1/transferencias/pix").header(HttpHeaders.AUTHORIZATION, origem.bearer())
				.header("Idempotency-Key", UUID.randomUUID().toString())
				.contentType(MediaType.APPLICATION_JSON)
				.content("{ \"chaveDestino\": \"" + chave + "\", \"valor\": 50.00, \"descricao\": \"" + descricao
						+ "\" }"))
				.andExpect(status().isCreated());
	}

	private Lancamento aguardarCategorizado(Cliente cliente, TipoMovimento movimento) {
		UUID contaId = contaRepository.findByUsuarioId(cliente.usuarioId()).orElseThrow().getId();
		return await().atMost(Duration.ofSeconds(20)).until(() -> {
			List<Lancamento> lancamentos = lancamentoRepository.findByContaId(contaId);
			return lancamentos.stream().filter(l -> l.getTipoMovimento() == movimento).findFirst().orElse(null);
		}, l -> l != null && l.getCategoria() != null);
	}

	private TransacaoConcluidaEvento evento(String transacaoId) {
		String payload = jdbcTemplate.queryForObject(
				"select payload::text from outbox_evento where payload ->> 'transacaoId' = ?", String.class,
				transacaoId);
		return jsonMapper.readValue(payload, TransacaoConcluidaEvento.class);
	}

}
