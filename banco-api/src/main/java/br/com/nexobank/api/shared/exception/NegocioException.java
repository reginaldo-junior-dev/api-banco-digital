package br.com.nexobank.api.shared.exception;

/**
 * Base dos erros de negócio. O GlobalExceptionHandler converte em ProblemDetail
 * usando o status e o título do código.
 */
public abstract class NegocioException extends RuntimeException {

	private final CodigoErro codigo;

	protected NegocioException(CodigoErro codigo, String detalhe) {
		super(detalhe);
		this.codigo = codigo;
	}

	public CodigoErro getCodigo() {
		return codigo;
	}

}
