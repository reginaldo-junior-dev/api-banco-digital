package br.com.nexobank.api.transacao.exception;

import br.com.nexobank.api.shared.exception.CodigoErro;
import br.com.nexobank.api.shared.exception.NegocioException;

public class SaldoInsuficienteException extends NegocioException {

	public SaldoInsuficienteException() {
		super(CodigoErro.SALDO_INSUFICIENTE, "Saldo insuficiente para realizar a operação.");
	}

}
