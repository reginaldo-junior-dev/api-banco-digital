package br.com.nexobank.api.transacao.exception;

import java.math.BigDecimal;

import br.com.nexobank.api.shared.exception.CodigoErro;
import br.com.nexobank.api.shared.exception.NegocioException;
import br.com.nexobank.api.shared.util.Moeda;

public class LimitePorOperacaoExcedidoException extends NegocioException {

	public LimitePorOperacaoExcedidoException(BigDecimal limite) {
		super(CodigoErro.LIMITE_POR_OPERACAO_EXCEDIDO,
				"O valor excede o limite de " + Moeda.formatar(limite) + " por operação.");
	}

}
