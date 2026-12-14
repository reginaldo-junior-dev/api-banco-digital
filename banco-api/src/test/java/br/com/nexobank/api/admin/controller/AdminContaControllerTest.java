package br.com.nexobank.api.admin.controller;

import static br.com.nexobank.api.DadosTeste.loginJson;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import com.jayway.jsonpath.JsonPath;

import br.com.nexobank.api.IntegrationTest;
import br.com.nexobank.api.conta.repository.ContaRepository;

class AdminContaControllerTest extends IntegrationTest {

	@Autowired
	private ContaRepository contaRepository;

	private String admin;

	@BeforeEach
	void loginDoAdmin() throws Exception {
		String resposta = mockMvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
				.content(loginJson(ADMIN_EMAIL, ADMIN_SENHA)))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();
		admin = "Bearer " + JsonPath.read(resposta, "$.token");
	}

	@Test
	void listaAsContasComTitularCompletoEFiltraPorStatus() throws Exception {
		Cliente ativo = novoCliente("Ana Admin Silva");
		depositar(ativo, "123.45");
		Cliente bloqueado = novoCliente("Bruno Admin Costa");
		bloqueio(contaId(bloqueado), "{ \"bloqueada\": true, \"motivo\": \"Suspeita de fraude\" }")
				.andExpect(status().isOk());

		mockMvc.perform(get("/api/v1/admin/contas?size=100").header(HttpHeaders.AUTHORIZATION, admin))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.conteudo[*].titular", hasItem("Ana Admin Silva")))
				.andExpect(jsonPath("$.conteudo[*].email", hasItem(ativo.email())))
				.andExpect(jsonPath("$.conteudo[?(@.titular == 'Ana Admin Silva')].saldo", hasItem(123.45)))
				.andExpect(jsonPath("$.conteudo[?(@.titular == 'Ana Admin Silva')].numero",
						hasItem(ativo.numeroConta())));

		mockMvc.perform(get("/api/v1/admin/contas?status=BLOQUEADA&size=100")
						.header(HttpHeaders.AUTHORIZATION, admin))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.conteudo[*].status", everyItem(is("BLOQUEADA"))))
				.andExpect(jsonPath("$.conteudo[*].titular", hasItem("Bruno Admin Costa")))
				.andExpect(jsonPath("$.conteudo[*].titular", not(hasItem("Ana Admin Silva"))))
				.andExpect(jsonPath("$.conteudo[?(@.titular == 'Bruno Admin Costa')].motivoBloqueio",
						hasItem("Suspeita de fraude")));
	}

	@Test
	void contaBloqueadaNaoDepositaNemRecebePixEDesbloquearLiberaELimpaOMotivo() throws Exception {
		Cliente cliente = novoCliente("Carla Bloqueio");
		String chave = criarChaveEmail(cliente);
		Cliente pagador = novoCliente("Davi Pagador");
		depositar(pagador, "100.00");
		UUID contaId = contaId(cliente);

		bloqueio(contaId, "{ \"bloqueada\": true, \"motivo\": \"Suspeita de fraude\" }")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.id").value(contaId.toString()))
				.andExpect(jsonPath("$.status").value("BLOQUEADA"))
				.andExpect(jsonPath("$.motivoBloqueio").value("Suspeita de fraude"))
				.andExpect(jsonPath("$.titular").value("Carla Bloqueio"));

		depositar(cliente, "10.00")
				.andExpect(status().is(422))
				.andExpect(jsonPath("$.codigo").value("CONTA_BLOQUEADA"));
		pix(pagador, chave, "10.00")
				.andExpect(status().is(422))
				.andExpect(jsonPath("$.codigo").value("CONTA_DESTINO_INDISPONIVEL"));

		bloqueio(contaId, "{ \"bloqueada\": false, \"motivo\": \"qualquer coisa\" }")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("ATIVA"))
				.andExpect(jsonPath("$.motivoBloqueio").value(nullValue()));
		depositar(cliente, "10.00").andExpect(status().isCreated());
		pix(pagador, chave, "10.00").andExpect(status().isCreated());
	}

	@Test
	void bloquearSemMotivoRetorna400() throws Exception {
		UUID contaId = contaId(novoCliente("Edu Sem Motivo"));

		bloqueio(contaId, "{ \"bloqueada\": true }")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.codigo").value("DADOS_INVALIDOS"))
				.andExpect(jsonPath("$.campos[*].campo", hasItem("motivo")));
		bloqueio(contaId, "{ \"bloqueada\": true, \"motivo\": \"   \" }")
				.andExpect(status().isBadRequest());
		bloqueio(contaId, "{ \"motivo\": \"sem o campo bloqueada\" }")
				.andExpect(status().isBadRequest());
	}

	@Test
	void contaInexistenteRetorna404() throws Exception {
		bloqueio(UUID.randomUUID(), "{ \"bloqueada\": true, \"motivo\": \"Teste\" }")
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.codigo").value("RECURSO_NAO_ENCONTRADO"));
	}

	@Test
	void statusInvalidoRetorna400() throws Exception {
		mockMvc.perform(get("/api/v1/admin/contas?status=CONGELADA").header(HttpHeaders.AUTHORIZATION, admin))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.codigo").value("DADOS_INVALIDOS"));
	}

	@Test
	void clienteNaoBloqueiaConta() throws Exception {
		Cliente cliente = novoCliente("Fabi Intrusa");

		mockMvc.perform(patch("/api/v1/admin/contas/" + contaId(cliente) + "/bloqueio")
						.header(HttpHeaders.AUTHORIZATION, cliente.bearer())
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"bloqueada\": true, \"motivo\": \"Teste\" }"))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.codigo").value("ACESSO_NEGADO"));
	}

	private ResultActions bloqueio(UUID contaId, String corpo) throws Exception {
		return mockMvc.perform(patch("/api/v1/admin/contas/" + contaId + "/bloqueio")
				.header(HttpHeaders.AUTHORIZATION, admin)
				.contentType(MediaType.APPLICATION_JSON).content(corpo));
	}

	private UUID contaId(Cliente cliente) {
		return contaRepository.findByUsuarioId(cliente.usuarioId()).orElseThrow().getId();
	}

}
