package br.com.nexobank.api.transacao.exception;

import br.com.nexobank.api.shared.exception.CodigoErro;
import br.com.nexobank.api.shared.exception.NegocioException;

public class TransferenciaParaPropriaContaException extends NegocioException {

	public TransferenciaParaPropriaContaException() {
		super(CodigoErro.TRANSFERENCIA_PARA_PROPRIA_CONTA, "Não é possível fazer um Pix para a própria conta.");
	}

}
