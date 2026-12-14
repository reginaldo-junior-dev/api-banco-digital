package br.com.nexobank.api.chavepix.exception;

import br.com.nexobank.api.shared.exception.CodigoErro;
import br.com.nexobank.api.shared.exception.NegocioException;

public class ChavePixNaoEncontradaException extends NegocioException {

	public ChavePixNaoEncontradaException() {
		super(CodigoErro.CHAVE_PIX_NAO_ENCONTRADA, "Chave Pix não encontrada.");
	}

}
