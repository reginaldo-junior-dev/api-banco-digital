package br.com.nexobank.api.chavepix.exception;

import br.com.nexobank.api.shared.exception.CodigoErro;
import br.com.nexobank.api.shared.exception.NegocioException;

public class ChavePixJaCadastradaException extends NegocioException {

	public ChavePixJaCadastradaException() {
		super(CodigoErro.CHAVE_PIX_JA_CADASTRADA, "Esta chave Pix já está cadastrada.");
	}

}
