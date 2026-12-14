package br.com.nexobank.api;

import static br.com.nexobank.api.DadosTeste.cadastroJson;
import static br.com.nexobank.api.DadosTeste.cpfValido;
import static br.com.nexobank.api.DadosTeste.emailUnico;
import static br.com.nexobank.api.DadosTeste.loginJson;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.jayway.jsonpath.JsonPath;

/**
 * Base dos testes de integração: um único contexto (e um único par de containers)
 * compartilhado por todas as classes que estendem esta.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@TestPropertySource(properties = {
		"nexo.jwt.secret=" + IntegrationTest.JWT_SECRET,
		"nexo.admin.email=" + IntegrationTest.ADMIN_EMAIL,
		"nexo.admin.senha=" + IntegrationTest.ADMIN_SENHA
})
public abstract class IntegrationTest {

	public static final String JWT_SECRET = "segredo-de-teste-com-mais-de-32-caracteres";
	public static final String ADMIN_EMAIL = "admin@teste.nexobank.dev";
	public static final String ADMIN_SENHA = "admin12345";
	protected static final String SENHA_PADRAO = "senha1234";

	@Autowired
	protected MockMvc mockMvc;

	/** Cadastra um cliente novo (com conta) e faz login. */
	protected Cliente novoCliente(String nome) throws Exception {
		String cpf = cpfValido();
		String email = emailUnico();
		String cadastro = mockMvc.perform(post("/api/v1/auth/cadastro").contentType(MediaType.APPLICATION_JSON)
				.content(cadastroJson(nome, cpf, email, SENHA_PADRAO)))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString();
		String login = mockMvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
				.content(loginJson(email, SENHA_PADRAO)))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();
		return new Cliente(UUID.fromString(JsonPath.read(cadastro, "$.usuarioId")), nome, cpf, email,
				JsonPath.read(cadastro, "$.conta.numero"), "Bearer " + JsonPath.read(login, "$.token"));
	}

	/** Depósito com uma Idempotency-Key nova. */
	protected ResultActions depositar(Cliente cliente, String valor) throws Exception {
		return mockMvc.perform(post("/api/v1/depositos")
				.header(HttpHeaders.AUTHORIZATION, cliente.bearer())
				.header("Idempotency-Key", UUID.randomUUID().toString())
				.contentType(MediaType.APPLICATION_JSON)
				.content("{ \"valor\": " + valor + " }"));
	}

	protected record Cliente(UUID usuarioId, String nome, String cpf, String email, String numeroConta,
			String bearer) {
	}

}
