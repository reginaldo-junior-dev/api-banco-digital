package br.com.nexobank.api.shared.exception;

/**
 * Recurso inexistente ou de outro usuário. Nos dois casos a resposta é 404,
 * para não revelar que o recurso existe (seção 9).
 */
public class RecursoNaoEncontradoException extends NegocioException {

	public RecursoNaoEncontradoException(String detalhe) {
		super(CodigoErro.RECURSO_NAO_ENCONTRADO, detalhe);
	}

}
