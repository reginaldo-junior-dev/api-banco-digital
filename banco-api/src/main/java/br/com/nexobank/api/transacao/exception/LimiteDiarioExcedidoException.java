package br.com.nexobank.api.transacao.exception;

import java.math.BigDecimal;

import br.com.nexobank.api.shared.exception.CodigoErro;
import br.com.nexobank.api.shared.exception.NegocioException;
import br.com.nexobank.api.shared.util.Moeda;

public class LimiteDiarioExcedidoException extends NegocioException {

	public LimiteDiarioExcedidoException(BigDecimal limite) {
		super(CodigoErro.LIMITE_DIARIO_EXCEDIDO, "Este Pix ultrapassa o limite diário de "
				+ Moeda.formatar(limite) + " em envios.");
	}

}
