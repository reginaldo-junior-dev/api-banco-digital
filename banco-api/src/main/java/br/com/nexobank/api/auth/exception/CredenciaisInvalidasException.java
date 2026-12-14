package br.com.nexobank.api.auth.exception;

import br.com.nexobank.api.shared.exception.CodigoErro;
import br.com.nexobank.api.shared.exception.NegocioException;

public class CredenciaisInvalidasException extends NegocioException {

	public CredenciaisInvalidasException() {
		super(CodigoErro.CREDENCIAIS_INVALIDAS, "E-mail ou senha inválidos.");
	}

}
