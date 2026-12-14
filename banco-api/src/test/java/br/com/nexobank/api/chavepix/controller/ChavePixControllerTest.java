package br.com.nexobank.api.chavepix.controller;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.matchesPattern;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.concurrent.ThreadLocalRandom;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import com.jayway.jsonpath.JsonPath;

import br.com.nexobank.api.IntegrationTest;

class ChavePixControllerTest extends IntegrationTest {

	@Test
	void criaChaveCpfComOCpfDoUsuario() throws Exception {
		Cliente cliente = novoCliente("Ana Lima");

		criar(cliente, "{ \"tipo\": \"CPF\" }")
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.id").isNotEmpty())
				.andExpect(jsonPath("$.tipo").value("CPF"))
				.andExpect(jsonPath("$.valor").value(cliente.cpf()))
				.andExpect(jsonPath("$.criadaEm").isNotEmpty());
	}

	@Test
	void criaChaveEmailComOEmailDoUsuario() throws Exception {
		Cliente cliente = novoCliente("Bia Costa");

		criar(cliente, "{ \"tipo\": \"EMAIL\" }")
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.tipo").value("EMAIL"))
				.andExpect(jsonPath("$.valor").value(cliente.email()));
	}

	@Test
	void criaChaveTelefone() throws Exception {
		Cliente cliente = novoCliente("Caio Reis");
		String telefone = telefoneUnico();

		criar(cliente, "{ \"tipo\": \"TELEFONE\", \"valor\": \"" + telefone + "\" }")
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.tipo").value("TELEFONE"))
				.andExpect(jsonPath("$.valor").value(telefone));
	}

	@Test
	void criaChaveAleatoriaComUuid() throws Exception {
		Cliente cliente = novoCliente("Duda Melo");

		criar(cliente, "{ \"tipo\": \"ALEATORIA\" }")
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.tipo").value("ALEATORIA"))
				.andExpect(jsonPath("$.valor").value(matchesPattern("[0-9a-f-]{36}")));
	}

	@Test
	void telefoneForaDoFormatoRetorna400() throws Exception {
		Cliente cliente = novoCliente("Edu Nunes");

		criar(cliente, "{ \"tipo\": \"TELEFONE\", \"valor\": \"21999998888\" }")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.codigo").value("DADOS_INVALIDOS"))
				.andExpect(jsonPath("$.campos[*].campo", hasItem("valor")));
	}

	@Test
	void valorInformadoEmChaveEmailRetorna400() throws Exception {
		Cliente cliente = novoCliente("Fabi Rocha");

		criar(cliente, "{ \"tipo\": \"EMAIL\", \"valor\": \"outro@email.com\" }")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.codigo").value("DADOS_INVALIDOS"));
	}

	@Test
	void sextaChaveRetorna422() throws Exception {
		Cliente cliente = novoCliente("Gil Prado");
		criar(cliente, "{ \"tipo\": \"CPF\" }").andExpect(status().isCreated());
		criar(cliente, "{ \"tipo\": \"EMAIL\" }").andExpect(status().isCreated());
		criar(cliente, "{ \"tipo\": \"ALEATORIA\" }").andExpect(status().isCreated());
		criar(cliente, "{ \"tipo\": \"ALEATORIA\" }").andExpect(status().isCreated());
		criar(cliente, "{ \"tipo\": \"ALEATORIA\" }").andExpect(status().isCreated());

		criar(cliente, "{ \"tipo\": \"ALEATORIA\" }")
				.andExpect(status().is(422))
				.andExpect(jsonPath("$.codigo").value("LIMITE_CHAVES_ATINGIDO"));
	}

	@Test
	void chaveDuplicadaDoProprioUsuarioRetorna409() throws Exception {
		Cliente cliente = novoCliente("Hana Dias");
		criar(cliente, "{ \"tipo\": \"CPF\" }").andExpect(status().isCreated());

		criar(cliente, "{ \"tipo\": \"CPF\" }")
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.codigo").value("CHAVE_PIX_JA_CADASTRADA"));
	}

	@Test
	void telefoneJaCadastradoPorOutraPessoaRetorna409() throws Exception {
		String telefone = telefoneUnico();
		criar(novoCliente("Igor Alves"), "{ \"tipo\": \"TELEFONE\", \"valor\": \"" + telefone + "\" }")
				.andExpect(status().isCreated());

		criar(novoCliente("Juca Brito"), "{ \"tipo\": \"TELEFONE\", \"valor\": \"" + telefone + "\" }")
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.codigo").value("CHAVE_PIX_JA_CADASTRADA"));
	}

	@Test
	void listaSoAsChavesDoUsuario() throws Exception {
		Cliente cliente = novoCliente("Kika Teles");
		criar(cliente, "{ \"tipo\": \"CPF\" }").andExpect(status().isCreated());
		criar(cliente, "{ \"tipo\": \"EMAIL\" }").andExpect(status().isCreated());
		criar(novoCliente("Outro Cliente"), "{ \"tipo\": \"EMAIL\" }").andExpect(status().isCreated());

		mockMvc.perform(get("/api/v1/chaves-pix").header(HttpHeaders.AUTHORIZATION, cliente.bearer()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$", hasSize(2)))
				.andExpect(jsonPath("$[*].tipo", hasItem("CPF")))
				.andExpect(jsonPath("$[*].tipo", hasItem("EMAIL")));
	}

	@Test
	void apagaAPropriaChave() throws Exception {
		Cliente cliente = novoCliente("Lia Moura");
		String id = idDe(criar(cliente, "{ \"tipo\": \"EMAIL\" }"));

		mockMvc.perform(delete("/api/v1/chaves-pix/" + id).header(HttpHeaders.AUTHORIZATION, cliente.bearer()))
				.andExpect(status().isNoContent());
		mockMvc.perform(get("/api/v1/chaves-pix").header(HttpHeaders.AUTHORIZATION, cliente.bearer()))
				.andExpect(jsonPath("$", hasSize(0)));
	}

	@Test
	void apagarChaveDeOutroRetorna404() throws Exception {
		String id = idDe(criar(novoCliente("Dono Chave"), "{ \"tipo\": \"EMAIL\" }"));
		Cliente intruso = novoCliente("Intruso Silva");

		mockMvc.perform(delete("/api/v1/chaves-pix/" + id).header(HttpHeaders.AUTHORIZATION, intruso.bearer()))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.codigo").value("RECURSO_NAO_ENCONTRADO"));
	}

	@Test
	void consultaDevolveDadosMascarados() throws Exception {
		Cliente dono = novoCliente("Reginaldo Junior Wagner da Silva");
		criar(dono, "{ \"tipo\": \"EMAIL\" }").andExpect(status().isCreated());
		Cliente consultante = novoCliente("Quem Consulta");
		String cpf = dono.cpf();

		mockMvc.perform(get("/api/v1/chaves-pix/consulta/" + dono.email())
						.header(HttpHeaders.AUTHORIZATION, consultante.bearer()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.titular").value("Reginaldo J. W. S."))
				.andExpect(jsonPath("$.documento")
						.value("***." + cpf.substring(3, 6) + "." + cpf.substring(6, 9) + "-**"))
				.andExpect(jsonPath("$.agencia").value("0001"))
				.andExpect(jsonPath("$.conta").value("****" + dono.numeroConta().substring(4)));
	}

	@Test
	void consultaDeChaveInexistenteRetorna404() throws Exception {
		Cliente cliente = novoCliente("Mel Souza");

		mockMvc.perform(get("/api/v1/chaves-pix/consulta/ninguem@nexobank.dev")
						.header(HttpHeaders.AUTHORIZATION, cliente.bearer()))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.codigo").value("CHAVE_PIX_NAO_ENCONTRADA"));
	}

	private ResultActions criar(Cliente cliente, String json) throws Exception {
		return mockMvc.perform(post("/api/v1/chaves-pix").header(HttpHeaders.AUTHORIZATION, cliente.bearer())
				.contentType(MediaType.APPLICATION_JSON).content(json));
	}

	private static String idDe(ResultActions resultado) throws Exception {
		return JsonPath.read(resultado.andReturn().getResponse().getContentAsString(), "$.id");
	}

	private static String telefoneUnico() {
		return "+5521" + (900_000_000 + ThreadLocalRandom.current().nextInt(99_999_999));
	}

}
