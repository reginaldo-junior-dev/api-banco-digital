package br.com.nexobank.api.usuario.exception;

import br.com.nexobank.api.shared.exception.CodigoErro;
import br.com.nexobank.api.shared.exception.NegocioException;

public class EmailJaCadastradoException extends NegocioException {

	public EmailJaCadastradoException() {
		super(CodigoErro.EMAIL_JA_CADASTRADO, "Já existe um usuário cadastrado com este e-mail.");
	}

}
