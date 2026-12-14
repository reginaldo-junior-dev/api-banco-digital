package br.com.nexobank.api.shared.idempotencia;

import br.com.nexobank.api.shared.exception.CodigoErro;
import br.com.nexobank.api.shared.exception.NegocioException;

public class IdempotencyKeyInvalidaException extends NegocioException {

	public IdempotencyKeyInvalidaException() {
		super(CodigoErro.IDEMPOTENCY_KEY_INVALIDA, "O header Idempotency-Key é obrigatório e deve ser um UUID válido.");
	}

}
