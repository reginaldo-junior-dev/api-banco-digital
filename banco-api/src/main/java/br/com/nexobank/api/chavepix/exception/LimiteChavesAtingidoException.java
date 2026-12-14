package br.com.nexobank.api.chavepix.exception;

import br.com.nexobank.api.shared.exception.CodigoErro;
import br.com.nexobank.api.shared.exception.NegocioException;

public class LimiteChavesAtingidoException extends NegocioException {

	public LimiteChavesAtingidoException(int limite) {
		super(CodigoErro.LIMITE_CHAVES_ATINGIDO, "A conta já possui o máximo de " + limite + " chaves Pix.");
	}

}
