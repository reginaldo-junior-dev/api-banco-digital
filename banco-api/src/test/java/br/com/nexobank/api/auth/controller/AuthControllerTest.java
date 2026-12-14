package br.com.nexobank.api.auth.controller;

import static br.com.nexobank.api.DadosTeste.cadastroJson;
import static br.com.nexobank.api.DadosTeste.cpfValido;
import static br.com.nexobank.api.DadosTeste.emailUnico;
import static br.com.nexobank.api.DadosTeste.loginJson;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.matchesPattern;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import com.auth0.jwt.JWT;
import com.auth0.jwt.algorithms.Algorithm;
import com.auth0.jwt.interfaces.DecodedJWT;
import com.jayway.jsonpath.JsonPath;

import br.com.nexobank.api.IntegrationTest;
import br.com.nexobank.api.conta.model.Conta;
import br.com.nexobank.api.conta.model.StatusConta;
import br.com.nexobank.api.conta.repository.ContaRepository;

class AuthControllerTest extends IntegrationTest {

	private static final String SENHA = "senha1234";

	@Autowired
	private ContaRepository contaRepository;

	@Test
	void cadastroComSucessoNormalizaEmailECpfECriaConta() throws Exception {
		String cpf = cpfValido();
		String cpfComMascara = cpf.substring(0, 3) + "." + cpf.substring(3, 6) + "." + cpf.substring(6, 9) + "-"
				+ cpf.substring(9);
		String email = emailUnico();

		String resposta = cadastrar(cadastroJson("Maria Silva", cpfComMascara, email.toUpperCase(), SENHA))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.usuarioId").isNotEmpty())
				.andExpect(jsonPath("$.nome").value("Maria Silva"))
				.andExpect(jsonPath("$.email").value(email))
				.andExpect(jsonPath("$.conta.agencia").value("0001"))
				.andExpect(jsonPath("$.conta.numero").value(matchesPattern("\\d{8}")))
				.andReturn().getResponse().getContentAsString();

		UUID usuarioId = UUID.fromString(JsonPath.read(resposta, "$.usuarioId"));
		Conta conta = contaRepository.findByUsuarioId(usuarioId).orElseThrow();
		assertThat(conta.getStatus()).isEqualTo(StatusConta.ATIVA);
		assertThat(conta.getSaldo()).isEqualByComparingTo("0.00");
		assertThat(conta.getMotivoBloqueio()).isNull();
	}

	@Test
	void emailDuplicadoRetorna409() throws Exception {
		String email = emailUnico();
		cadastrar(cadastroJson("Ana", cpfValido(), email, SENHA)).andExpect(status().isCreated());

		cadastrar(cadastroJson("Ana Outra", cpfValido(), email, SENHA))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.codigo").value("EMAIL_JA_CADASTRADO"));
	}

	@Test
	void cpfDuplicadoRetorna409() throws Exception {
		String cpf = cpfValido();
		cadastrar(cadastroJson("Bruno", cpf, emailUnico(), SENHA)).andExpect(status().isCreated());

		cadastrar(cadastroJson("Bruno Outro", cpf, emailUnico(), SENHA))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.codigo").value("CPF_JA_CADASTRADO"));
	}

	@Test
	void cpfInvalidoRetorna400() throws Exception {
		cadastrar(cadastroJson("Carla", "12345678900", emailUnico(), SENHA))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.codigo").value("DADOS_INVALIDOS"))
				.andExpect(jsonPath("$.campos[*].campo", hasItem("cpf")));
	}

	@Test
	void senhaFracaRetorna400() throws Exception {
		cadastrar(cadastroJson("Davi", cpfValido(), emailUnico(), "somenteletras"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.codigo").value("DADOS_INVALIDOS"))
				.andExpect(jsonPath("$.campos[*].campo", hasItem("senha")));
	}

	@Test
	void senhaAcimaDe72BytesRetorna400() throws Exception {
		// 40 caracteres acentuados = 80 bytes em UTF-8, embora sejam só 41 caracteres.
		String senha = "é".repeat(40) + "1";

		cadastrar(cadastroJson("Eva", cpfValido(), emailUnico(), senha))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.codigo").value("DADOS_INVALIDOS"))
				.andExpect(jsonPath("$.campos[*].mensagem", hasItem("A senha deve ter no máximo 72 caracteres")));
	}

	@Test
	void loginComSucessoDevolveTokenDe60Minutos() throws Exception {
		String email = emailUnico();
		String usuarioId = JsonPath.read(cadastrar(cadastroJson("Fabio", cpfValido(), email, SENHA))
				.andReturn().getResponse().getContentAsString(), "$.usuarioId");

		String resposta = login(email, SENHA)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.tipo").value("Bearer"))
				.andReturn().getResponse().getContentAsString();

		DecodedJWT jwt = JWT.decode(JsonPath.read(resposta, "$.token"));
		assertThat(jwt.getSubject()).isEqualTo(usuarioId);
		assertThat(jwt.getClaim("perfil").asString()).isEqualTo("CLIENTE");
		assertThat(Duration.between(jwt.getIssuedAtAsInstant(), jwt.getExpiresAtAsInstant()))
				.isEqualTo(Duration.ofMinutes(60));
		String expiraEm = JsonPath.read(resposta, "$.expiraEm");
		assertThat(OffsetDateTime.parse(expiraEm).toInstant()).isEqualTo(jwt.getExpiresAtAsInstant());
	}

	@Test
	void loginComSenhaErradaRetorna401() throws Exception {
		String email = emailUnico();
		cadastrar(cadastroJson("Gabi", cpfValido(), email, SENHA)).andExpect(status().isCreated());

		login(email, "outraSenha99")
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.codigo").value("CREDENCIAIS_INVALIDAS"));
	}

	@Test
	void loginComEmailInexistenteRetornaMesmoErro() throws Exception {
		login(emailUnico(), SENHA)
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.codigo").value("CREDENCIAIS_INVALIDAS"));
	}

	@Test
	void loginComSenhaAcimaDe72BytesRetorna401() throws Exception {
		String email = emailUnico();
		cadastrar(cadastroJson("Hugo", cpfValido(), email, SENHA)).andExpect(status().isCreated());

		login(email, "é".repeat(40) + "1")
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.codigo").value("CREDENCIAIS_INVALIDAS"));
	}

	@Test
	void tokenExpiradoRetorna401() throws Exception {
		Instant passado = Instant.now().minus(Duration.ofHours(2));
		String token = JWT.create()
				.withSubject(java.util.UUID.randomUUID().toString())
				.withClaim("perfil", "CLIENTE")
				.withIssuedAt(passado)
				.withExpiresAt(passado.plus(Duration.ofMinutes(60)))
				.sign(Algorithm.HMAC256(JWT_SECRET));

		mockMvc.perform(get("/api/v1/contas/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.codigo").value("NAO_AUTENTICADO"));
	}

	private ResultActions cadastrar(String json) throws Exception {
		return mockMvc.perform(post("/api/v1/auth/cadastro").contentType(MediaType.APPLICATION_JSON).content(json));
	}

	private ResultActions login(String email, String senha) throws Exception {
		return mockMvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
				.content(loginJson(email, senha)));
	}

}
