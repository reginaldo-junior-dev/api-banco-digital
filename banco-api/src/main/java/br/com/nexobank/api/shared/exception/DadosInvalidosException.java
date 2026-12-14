package br.com.nexobank.api.shared.exception;

import java.util.List;

/**
 * Validação que depende de regra (não cabe em anotação de Bean Validation).
 * Sai como 400 DADOS_INVALIDOS com a propriedade "campos".
 */
public class DadosInvalidosException extends NegocioException {

	private final List<CampoInvalido> campos;

	public DadosInvalidosException(String campo, String mensagem) {
		super(CodigoErro.DADOS_INVALIDOS, mensagem);
		this.campos = List.of(new CampoInvalido(campo, mensagem));
	}

	public List<CampoInvalido> getCampos() {
		return campos;
	}

}
