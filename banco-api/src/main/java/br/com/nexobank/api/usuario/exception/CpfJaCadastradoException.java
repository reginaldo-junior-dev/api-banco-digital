package br.com.nexobank.api.usuario.exception;

import br.com.nexobank.api.shared.exception.CodigoErro;
import br.com.nexobank.api.shared.exception.NegocioException;

public class CpfJaCadastradoException extends NegocioException {

	public CpfJaCadastradoException() {
		super(CodigoErro.CPF_JA_CADASTRADO, "Já existe um usuário cadastrado com este CPF.");
	}

}
