package br.com.nexobank.api.config;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Segredo do JWT (JWT_SECRET). Com menos de 32 caracteres a aplicação não sobe.
 */
@Validated
@ConfigurationProperties("nexo.jwt")
public record JwtProperties(
		@NotBlank(message = "JWT_SECRET é obrigatório")
		@Size(min = 32, message = "JWT_SECRET deve ter pelo menos 32 caracteres") String secret) {
}
