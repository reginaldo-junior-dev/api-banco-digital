package br.com.nexobank.api.config;

import jakarta.validation.constraints.NotBlank;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Credenciais do administrador criado na inicialização (ADMIN_EMAIL e ADMIN_SENHA).
 * Sem elas a aplicação não sobe.
 */
@Validated
@ConfigurationProperties("nexo.admin")
public record AdminProperties(
		@NotBlank(message = "ADMIN_EMAIL é obrigatório") String email,
		@NotBlank(message = "ADMIN_SENHA é obrigatória") String senha) {
}
