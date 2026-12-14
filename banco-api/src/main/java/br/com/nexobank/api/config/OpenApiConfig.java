package br.com.nexobank.api.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;

@Configuration
public class OpenApiConfig {

	private static final String BEARER = "bearerAuth";

	/** Inclui o botão "Authorize" do Swagger UI: o token colado lá vai no header Authorization: Bearer. */
	@Bean
	public OpenAPI openApi() {
		return new OpenAPI()
				.info(new Info()
						.title("Nexo Bank API")
						.description("""
								API REST de um banco digital simulado: cadastro, conta, chaves Pix, depósito, saque, \
								Pix, extrato com categorização e resumo mensal.

								**Como usar**
								1. `POST /auth/cadastro` para criar um cliente (já vem com conta).
								2. `POST /auth/login` e copie o `token`.
								3. Clique em **Authorize** e cole só o token (sem "Bearer").
								4. Depósito, saque e Pix exigem o header `Idempotency-Key` (um UUID novo por operação).

								Erros seguem o formato ProblemDetail (RFC 7807), com a propriedade `codigo`. \
								Os e-mails das operações chegam no Mailpit (http://localhost:8025).""")
						.version("v1"))
				.components(new Components().addSecuritySchemes(BEARER, new SecurityScheme()
						.type(SecurityScheme.Type.HTTP)
						.scheme("bearer")
						.bearerFormat("JWT")))
				.addSecurityItem(new SecurityRequirement().addList(BEARER));
	}

}
