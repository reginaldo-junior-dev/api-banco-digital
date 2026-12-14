package br.com.nexobank.api.shared.idempotencia;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.ResultActions;

import com.jayway.jsonpath.JsonPath;

import br.com.nexobank.api.IntegrationTest;
import br.com.nexobank.api.conta.model.Conta;
import br.com.nexobank.api.conta.repository.ContaRepository;
import br.com.nexobank.api.transacao.model.TipoMovimento;
import br.com.nexobank.api.transacao.repository.LancamentoRepository;

class IdempotenciaTest extends IntegrationTest {

	@Autowired
	private ContaRepository contaRepository;

	@Autowired
	private LancamentoRepository lancamentoRepository;

	@Test
	void mesmaChaveEMesmoCorpoExecutaUmaVezEDevolveAMesmaResposta() throws Exception {
		Cliente cliente = novoCliente("Wanda Ribeiro");
		String chave = UUID.randomUUID().toString();
		String corpo = "{ \"valor\": 100.00, \"descricao\": \"Mesada\" }";

		String primeira = deposito(cliente, chave, corpo).andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString();
		String segunda = deposito(cliente, chave, corpo).andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString();

		assertThat((String) JsonPath.read(segunda, "$.id")).isEqualTo(JsonPath.read(primeira, "$.id"));
		assertThat((Double) JsonPath.read(segunda, "$.saldoAtual")).isEqualTo(100.00);
		assertThat((String) JsonPath.read(segunda, "$.criadaEm")).isEqualTo(JsonPath.read(primeira, "$.criadaEm"));
		Conta conta = conta(cliente);
		assertThat(conta.getSaldo()).isEqualByComparingTo("100.00");
		assertThat(lancamentoRepository.findByContaId(conta.getId())).hasSize(1);
	}

	@Test
	void mesmaChaveComCorpoDiferenteRetorna422() throws Exception {
		Cliente cliente = novoCliente("Xavier Prates");
		String chave = UUID.randomUUID().toString();
		deposito(cliente, chave, "{ \"valor\": 100.00 }").andExpect(status().isCreated());

		deposito(cliente, chave, "{ \"valor\": 200.00 }")
				.andExpect(status().is(422))
				.andExpect(jsonPath("$.codigo").value("IDEMPOTENCY_KEY_REUTILIZADA"));
		assertThat(conta(cliente).getSaldo()).isEqualByComparingTo("100.00");
	}

	@Test
	void mesmaChaveEmOutraOperacaoRetorna422() throws Exception {
		Cliente cliente = novoCliente("Yara Fontes");
		String chave = UUID.randomUUID().toString();
		deposito(cliente, chave, "{ \"valor\": 100.00 }").andExpect(status().isCreated());

		mockMvc.perform(post("/api/v1/saques").header(HttpHeaders.AUTHORIZATION, cliente.bearer())
						.header("Idempotency-Key", chave)
						.contentType(MediaType.APPLICATION_JSON).content("{ \"valor\": 100.00 }"))
				.andExpect(status().is(422))
				.andExpect(jsonPath("$.codigo").value("IDEMPOTENCY_KEY_REUTILIZADA"));
	}

	@Test
	void headerAusenteRetorna400() throws Exception {
		Cliente cliente = novoCliente("Zeca Matos");

		mockMvc.perform(post("/api/v1/depositos").header(HttpHeaders.AUTHORIZATION, cliente.bearer())
						.contentType(MediaType.APPLICATION_JSON).content("{ \"valor\": 10.00 }"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.codigo").value("IDEMPOTENCY_KEY_INVALIDA"));
		assertThat(conta(cliente).getSaldo()).isEqualByComparingTo("0.00");
	}

	@Test
	void headerQueNaoEhUuidRetorna400() throws Exception {
		Cliente cliente = novoCliente("Alice Neves");

		deposito(cliente, "nao-e-uuid", "{ \"valor\": 10.00 }")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.codigo").value("IDEMPOTENCY_KEY_INVALIDA"));
	}

	@Test
	void erroNaoGravaAChaveEPermiteTentarDeNovo() throws Exception {
		Cliente cliente = novoCliente("Breno Cardoso");
		String chave = UUID.randomUUID().toString();
		String corpo = "{ \"valor\": 30.00 }";

		mockMvc.perform(post("/api/v1/saques").header(HttpHeaders.AUTHORIZATION, cliente.bearer())
						.header("Idempotency-Key", chave)
						.contentType(MediaType.APPLICATION_JSON).content(corpo))
				.andExpect(status().is(422))
				.andExpect(jsonPath("$.codigo").value("SALDO_INSUFICIENTE"));

		depositar(cliente, "100.00").andExpect(status().isCreated());
		mockMvc.perform(post("/api/v1/saques").header(HttpHeaders.AUTHORIZATION, cliente.bearer())
						.header("Idempotency-Key", chave)
						.contentType(MediaType.APPLICATION_JSON).content(corpo))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.saldoAtual").value(70.00));
	}

	@Test
	void cincoRequisicoesSimultaneasComAMesmaChaveExecutamUmaVez() throws Exception {
		Cliente cliente = novoCliente("Carla Simultanea");
		String chave = UUID.randomUUID().toString();
		String corpo = "{ \"valor\": 40.00 }";
		int quantidade = 5;

		CountDownLatch largada = new CountDownLatch(1);
		List<Future<MockHttpServletResponse>> futuros = new ArrayList<>();
		try (ExecutorService executor = Executors.newFixedThreadPool(quantidade)) {
			for (int i = 0; i < quantidade; i++) {
				futuros.add(executor.submit(() -> {
					largada.await();
					return deposito(cliente, chave, corpo).andReturn().getResponse();
				}));
			}
			largada.countDown();
		}

		List<String> ids = new ArrayList<>();
		for (Future<MockHttpServletResponse> futuro : futuros) {
			MockHttpServletResponse resposta = futuro.get();
			assertThat(resposta.getStatus()).isEqualTo(201);
			ids.add(JsonPath.read(resposta.getContentAsString(), "$.id"));
		}
		assertThat(ids).containsOnly(ids.getFirst());
		Conta conta = conta(cliente);
		assertThat(conta.getSaldo()).isEqualByComparingTo("40.00");
		assertThat(lancamentoRepository.findByContaId(conta.getId())).hasSize(1);
	}

	@Test
	void cincoSaquesSimultaneosComAMesmaChaveRecebemExatamenteAMesmaResposta() throws Exception {
		Cliente cliente = novoCliente("Diego Concorrente");
		depositar(cliente, "100.00").andExpect(status().isCreated());
		String chave = UUID.randomUUID().toString();
		// O saldo só cobre um saque de 60,00: sem serializar por chave, as demais receberiam SALDO_INSUFICIENTE.
		String corpo = "{ \"valor\": 60.00 }";
		int quantidade = 5;

		CountDownLatch largada = new CountDownLatch(1);
		List<Future<MockHttpServletResponse>> futuros = new ArrayList<>();
		try (ExecutorService executor = Executors.newFixedThreadPool(quantidade)) {
			for (int i = 0; i < quantidade; i++) {
				futuros.add(executor.submit(() -> {
					largada.await();
					return mockMvc.perform(post("/api/v1/saques").header(HttpHeaders.AUTHORIZATION, cliente.bearer())
							.header("Idempotency-Key", chave)
							.contentType(MediaType.APPLICATION_JSON).content(corpo))
							.andReturn().getResponse();
				}));
			}
			largada.countDown();
		}

		List<Integer> status = new ArrayList<>();
		List<String> corpos = new ArrayList<>();
		for (Future<MockHttpServletResponse> futuro : futuros) {
			MockHttpServletResponse resposta = futuro.get();
			status.add(resposta.getStatus());
			corpos.add(resposta.getContentAsString());
		}
		assertThat(status).containsOnly(201);
		assertThat(corpos).containsOnly(corpos.getFirst());
		assertThat((Double) JsonPath.read(corpos.getFirst(), "$.saldoAtual")).isEqualTo(40.00);

		Conta conta = conta(cliente);
		assertThat(conta.getSaldo()).isEqualByComparingTo("40.00");
		assertThat(lancamentoRepository.findByContaId(conta.getId()))
				.filteredOn(l -> l.getTipoMovimento() == TipoMovimento.SAQUE)
				.hasSize(1);
	}

	private ResultActions deposito(Cliente cliente, String chave, String corpo) throws Exception {
		return mockMvc.perform(post("/api/v1/depositos").header(HttpHeaders.AUTHORIZATION, cliente.bearer())
				.header("Idempotency-Key", chave)
				.contentType(MediaType.APPLICATION_JSON).content(corpo));
	}

	private Conta conta(Cliente cliente) {
		return contaRepository.findByUsuarioId(cliente.usuarioId()).orElseThrow();
	}

}
