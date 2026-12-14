package br.com.nexobank.api.transacao.exception;

import br.com.nexobank.api.shared.exception.CodigoErro;
import br.com.nexobank.api.shared.exception.NegocioException;

public class CategoriaNaoEditavelException extends NegocioException {

	public CategoriaNaoEditavelException() {
		super(CodigoErro.CATEGORIA_NAO_EDITAVEL, "Só lançamentos de débito podem ter a categoria alterada.");
	}

}
