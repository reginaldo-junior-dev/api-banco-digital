package br.com.nexobank.api.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.jayway.jsonpath.JsonPath;

import br.com.nexobank.api.IntegrationTest;

class SwaggerDocumentacaoTest extends IntegrationTest {

	@Test
	void documentaAutenticacaoBearerExemplosEDescricoes() throws Exception {
		String docs = mockMvc.perform(get("/v3/api-docs")).andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();

		Map<String, Object> bearer = JsonPath.read(docs, "$.components.securitySchemes.bearerAuth");
		assertThat(bearer).containsEntry("type", "http").containsEntry("scheme", "bearer");

		// Cadastro e login são públicos: sem exigência de segurança na documentação.
		assertThat((List<?>) JsonPath.read(docs, "$.paths['/api/v1/auth/login'].post.security")).isEmpty();
		assertThat((List<?>) JsonPath.read(docs, "$.paths['/api/v1/auth/cadastro'].post.security")).isEmpty();

		// Exemplos realistas no lugar de "string".
		assertThat((String) JsonPath.read(docs, "$.components.schemas.PixRequest.properties.chaveDestino.example"))
				.isEqualTo("bruno@teste.com");
		List<String> descricaoChave = JsonPath.read(docs,
				"$.paths['/api/v1/transferencias/pix'].post.parameters[?(@.name == 'Idempotency-Key')].description");
		assertThat(descricaoChave).singleElement().asString().contains("UUID");

		// Todos os endpoints têm resumo.
		List<String> semResumo = JsonPath.read(docs, "$.paths.*.*[?(!@.summary)].operationId");
		assertThat(semResumo).isEmpty();
	}

}
