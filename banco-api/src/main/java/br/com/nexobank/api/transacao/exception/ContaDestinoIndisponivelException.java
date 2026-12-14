package br.com.nexobank.api.transacao.exception;

import br.com.nexobank.api.shared.exception.CodigoErro;
import br.com.nexobank.api.shared.exception.NegocioException;

public class ContaDestinoIndisponivelException extends NegocioException {

	public ContaDestinoIndisponivelException() {
		super(CodigoErro.CONTA_DESTINO_INDISPONIVEL, "A conta de destino não pode receber Pix no momento.");
	}

}
