package br.com.nexobank.api.transacao.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import br.com.nexobank.api.IntegrationTest;
import br.com.nexobank.api.conta.repository.ContaRepository;
import br.com.nexobank.api.transacao.model.Lancamento;
import br.com.nexobank.api.transacao.model.TipoMovimento;
import br.com.nexobank.api.transacao.repository.LancamentoRepository;

class AlterarCategoriaTest extends IntegrationTest {

	@Autowired
	private ContaRepository contaRepository;

	@Autowired
	private LancamentoRepository lancamentoRepository;

	@Test
	void debitoDaPropriaContaRecebeCategoriaDoUsuario() throws Exception {
		Cliente cliente = novoCliente("Joana Patch");
		Lancamento saque = saqueCategorizado(cliente);
		OffsetDateTime antes = saque.getAtualizadoEm();

		alterar(cliente, saque.getId(), "{ \"categoria\": \"COMPRAS\" }")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.id").value(saque.getId().toString()))
				.andExpect(jsonPath("$.tipo").value("DEBITO"))
				.andExpect(jsonPath("$.categoria").value("COMPRAS"))
				.andExpect(jsonPath("$.categoriaOrigem").value("USUARIO"));

		Lancamento depois = lancamentoRepository.findById(saque.getId()).orElseThrow();
		assertThat(depois.getAtualizadoEm()).isAfter(antes);
	}

	@Test
	void creditoRetorna422() throws Exception {
		Cliente cliente = novoCliente("Kauã Patch");
		depositar(cliente, "100.00");
		Lancamento deposito = lancamento(cliente, TipoMovimento.DEPOSITO);

		alterar(cliente, deposito.getId(), "{ \"categoria\": \"LAZER\" }")
				.andExpect(status().is(422))
				.andExpect(jsonPath("$.codigo").value("CATEGORIA_NAO_EDITAVEL"));
	}

	@Test
	void lancamentoDeOutroClienteRetorna404() throws Exception {
		Lancamento saqueDoDono = saqueCategorizado(novoCliente("Dono Patch"));
		Cliente intruso = novoCliente("Intruso Patch");

		alterar(intruso, saqueDoDono.getId(), "{ \"categoria\": \"LAZER\" }")
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.codigo").value("RECURSO_NAO_ENCONTRADO"));
	}

	@Test
	void lancamentoInexistenteRetorna404() throws Exception {
		Cliente cliente = novoCliente("Lara Patch");

		alterar(cliente, UUID.randomUUID(), "{ \"categoria\": \"LAZER\" }")
				.andExpect(status().isNotFound());
	}

	@Test
	void categoriaNaoAtribuivelOuDesconhecidaRetorna400() throws Exception {
		Cliente cliente = novoCliente("Mauro Patch");
		Lancamento saque = saqueCategorizado(cliente);

		alterar(cliente, saque.getId(), "{ \"categoria\": \"RECEITA\" }")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.codigo").value("DADOS_INVALIDOS"));
		alterar(cliente, saque.getId(), "{ \"categoria\": \"PIZZA\" }")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.codigo").value("DADOS_INVALIDOS"));
	}

	private Lancamento saqueCategorizado(Cliente cliente) throws Exception {
		depositar(cliente, "100.00");
		mockMvc.perform(post("/api/v1/saques").header(HttpHeaders.AUTHORIZATION, cliente.bearer())
				.header("Idempotency-Key", UUID.randomUUID().toString())
				.contentType(MediaType.APPLICATION_JSON).content("{ \"valor\": 20.00 }"))
				.andExpect(status().isCreated());
		// Espera a categorização automática terminar, para o teste não disputar com ela.
		return await().atMost(Duration.ofSeconds(20)).until(() -> lancamento(cliente, TipoMovimento.SAQUE),
				l -> l != null && l.getCategoria() != null);
	}

	private Lancamento lancamento(Cliente cliente, TipoMovimento movimento) {
		UUID contaId = contaRepository.findByUsuarioId(cliente.usuarioId()).orElseThrow().getId();
		return lancamentoRepository.findByContaId(contaId).stream()
				.filter(l -> l.getTipoMovimento() == movimento).findFirst().orElse(null);
	}

	private ResultActions alterar(Cliente cliente, UUID lancamentoId, String corpo) throws Exception {
		return mockMvc.perform(patch("/api/v1/contas/me/extrato/" + lancamentoId + "/categoria")
				.header(HttpHeaders.AUTHORIZATION, cliente.bearer())
				.contentType(MediaType.APPLICATION_JSON).content(corpo));
	}

}
