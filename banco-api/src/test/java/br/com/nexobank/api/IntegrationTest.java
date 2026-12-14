package br.com.nexobank.api;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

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

	@Autowired
	protected MockMvc mockMvc;

}
