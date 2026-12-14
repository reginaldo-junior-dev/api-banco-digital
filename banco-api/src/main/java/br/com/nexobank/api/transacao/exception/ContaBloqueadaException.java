package br.com.nexobank.api.transacao.exception;

import br.com.nexobank.api.shared.exception.CodigoErro;
import br.com.nexobank.api.shared.exception.NegocioException;

public class ContaBloqueadaException extends NegocioException {

	public ContaBloqueadaException() {
		super(CodigoErro.CONTA_BLOQUEADA, "A conta está bloqueada e não pode realizar operações.");
	}

}
