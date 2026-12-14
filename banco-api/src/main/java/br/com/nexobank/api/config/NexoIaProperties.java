package br.com.nexobank.api.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.AssertTrue;

/**
 * {@code nexo.ia.habilitada} (padrão false) escolhe o categorizador e a análise do resumo.
 * Com true, ANTHROPIC_API_KEY é obrigatória: sem ela a aplicação não sobe.
 */
@Validated
@ConfigurationProperties("nexo.ia")
public record NexoIaProperties(boolean habilitada, String chave) {

	@AssertTrue(message = "ANTHROPIC_API_KEY é obrigatória quando NEXO_IA_HABILITADA=true")
	public boolean isChaveInformadaQuandoHabilitada() {
		return !habilitada || (chave != null && !chave.isBlank());
	}

}
