package br.com.nexobank.api.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.AssertTrue;

/**
 * {@code nexo.demo.habilitado} (padrão false; true no perfil prod) cria os usuários de demonstração e liga o reset
 * diário. Habilitado, DEMO_SENHA é obrigatória: sem ela a aplicação não sobe.
 */
@Validated
@ConfigurationProperties("nexo.demo")
public record NexoDemoProperties(boolean habilitado, String senha) {

	@AssertTrue(message = "DEMO_SENHA é obrigatória quando o demo está habilitado")
	public boolean isSenhaInformadaQuandoHabilitado() {
		return !habilitado || (senha != null && !senha.isBlank());
	}

}
