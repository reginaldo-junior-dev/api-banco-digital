package br.com.nexobank.api.config;

import static br.com.nexobank.api.DadosTeste.cadastroJson;
import static br.com.nexobank.api.DadosTeste.cpfValido;
import static br.com.nexobank.api.DadosTeste.emailUnico;
import static br.com.nexobank.api.DadosTeste.loginJson;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

import com.jayway.jsonpath.JsonPath;

import br.com.nexobank.api.IntegrationTest;

class SegurancaTest extends IntegrationTest {

	@Test
	void semTokenRetorna401EmProblemDetail() throws Exception {
		mockMvc.perform(get("/api/v1/contas/me"))
				.andExpect(status().isUnauthorized())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.codigo").value("NAO_AUTENTICADO"))
				.andExpect(jsonPath("$.status").value(401))
				.andExpect(jsonPath("$.type").value("about:blank"))
				.andExpect(jsonPath("$.instance").value("/api/v1/contas/me"));
	}

	@Test
	void tokenMalformadoRetorna401() throws Exception {
		mockMvc.perform(get("/api/v1/contas/me").header(HttpHeaders.AUTHORIZATION, "Bearer nao-e-um-jwt"))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.codigo").value("NAO_AUTENTICADO"));
	}

	@Test
	void clienteAcessandoAdminRetorna403() throws Exception {
		String email = emailUnico();
		mockMvc.perform(post("/api/v1/auth/cadastro").contentType(MediaType.APPLICATION_JSON)
				.content(cadastroJson("Cliente", cpfValido(), email, "senha1234")))
				.andExpect(status().isCreated());

		mockMvc.perform(get("/api/v1/admin/contas").header(HttpHeaders.AUTHORIZATION, bearer(email, "senha1234")))
				.andExpect(status().isForbidden())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.codigo").value("ACESSO_NEGADO"));
	}

	@Test
	void adminSemContaChamandoContasMeRetorna403() throws Exception {
		mockMvc.perform(get("/api/v1/contas/me").header(HttpHeaders.AUTHORIZATION, bearer(ADMIN_EMAIL, ADMIN_SENHA)))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.codigo").value("ACESSO_NEGADO"));
	}

	private String bearer(String email, String senha) throws Exception {
		String resposta = mockMvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
				.content(loginJson(email, senha)))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();
		return "Bearer " + JsonPath.read(resposta, "$.token");
	}

}
