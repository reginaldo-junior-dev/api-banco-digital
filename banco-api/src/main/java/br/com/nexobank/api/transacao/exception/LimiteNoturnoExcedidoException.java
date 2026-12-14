package br.com.nexobank.api.transacao.exception;

import java.math.BigDecimal;

import br.com.nexobank.api.shared.exception.CodigoErro;
import br.com.nexobank.api.shared.exception.NegocioException;
import br.com.nexobank.api.shared.util.Moeda;

public class LimiteNoturnoExcedidoException extends NegocioException {

	public LimiteNoturnoExcedidoException(BigDecimal limite) {
		super(CodigoErro.LIMITE_NOTURNO_EXCEDIDO, "Das 20:00 às 05:59 o limite por Pix é de "
				+ Moeda.formatar(limite) + ".");
	}

}
