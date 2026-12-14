package br.com.nexobank.api.shared.idempotencia;

import br.com.nexobank.api.shared.exception.CodigoErro;
import br.com.nexobank.api.shared.exception.NegocioException;

public class IdempotencyKeyReutilizadaException extends NegocioException {

	public IdempotencyKeyReutilizadaException() {
		super(CodigoErro.IDEMPOTENCY_KEY_REUTILIZADA,
				"Esta Idempotency-Key já foi usada com uma requisição diferente.");
	}

}
