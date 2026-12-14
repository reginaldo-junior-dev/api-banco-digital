package br.com.nexobank.api.shared.exception;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.TypeMismatchException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * Converte exceções em ProblemDetail com a propriedade extra "codigo" (seção 10).
 * Exceções padrão do Spring MVC que não são de dados inválidos (404 de rota, 405 etc.)
 * continuam sendo tratadas pela classe base.
 */
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

	private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);
	private static final URI SEM_TIPO = URI.create("about:blank");

	@Override
	protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
			HttpHeaders headers, HttpStatusCode status, WebRequest request) {
		List<CampoInvalido> campos = ex.getBindingResult().getFieldErrors().stream()
				.map(e -> new CampoInvalido(e.getField(), e.getDefaultMessage()))
				.toList();
		return dadosInvalidos("Um ou mais campos são inválidos.", campos);
	}

	@Override
	protected ResponseEntity<Object> handleHandlerMethodValidationException(HandlerMethodValidationException ex,
			HttpHeaders headers, HttpStatusCode status, WebRequest request) {
		List<CampoInvalido> campos = new ArrayList<>();
		ex.getParameterValidationResults().forEach(resultado -> resultado.getResolvableErrors().forEach(erro -> {
			String campo = erro instanceof FieldError fieldError
					? fieldError.getField()
					: resultado.getMethodParameter().getParameterName();
			campos.add(new CampoInvalido(campo, erro.getDefaultMessage()));
		}));
		return dadosInvalidos("Um ou mais parâmetros são inválidos.", campos);
	}

	@Override
	protected ResponseEntity<Object> handleHttpMessageNotReadable(HttpMessageNotReadableException ex,
			HttpHeaders headers, HttpStatusCode status, WebRequest request) {
		return dadosInvalidos("O corpo da requisição está malformado ou ilegível.", List.of());
	}

	@Override
	protected ResponseEntity<Object> handleMissingServletRequestParameter(MissingServletRequestParameterException ex,
			HttpHeaders headers, HttpStatusCode status, WebRequest request) {
		return dadosInvalidos("Parâmetro obrigatório ausente.",
				List.of(new CampoInvalido(ex.getParameterName(), "é obrigatório")));
	}

	@Override
	protected ResponseEntity<Object> handleTypeMismatch(TypeMismatchException ex, HttpHeaders headers,
			HttpStatusCode status, WebRequest request) {
		String campo = ex instanceof MethodArgumentTypeMismatchException mismatch
				? mismatch.getName()
				: ex.getPropertyName();
		return dadosInvalidos("Um ou mais parâmetros são inválidos.",
				List.of(new CampoInvalido(campo, "valor inválido")));
	}

	@ExceptionHandler(NegocioException.class)
	public ResponseEntity<Object> handleNegocio(NegocioException ex) {
		return resposta(ex.getCodigo(), ex.getMessage());
	}

	@ExceptionHandler(DadosInvalidosException.class)
	public ResponseEntity<Object> handleDadosInvalidos(DadosInvalidosException ex) {
		return dadosInvalidos(ex.getMessage(), ex.getCampos());
	}

	@ExceptionHandler(AuthenticationException.class)
	public ResponseEntity<Object> handleNaoAutenticado(AuthenticationException ex) {
		return resposta(CodigoErro.NAO_AUTENTICADO, "É necessário um token válido para acessar este recurso.");
	}

	@ExceptionHandler(AccessDeniedException.class)
	public ResponseEntity<Object> handleAcessoNegado(AccessDeniedException ex) {
		return resposta(CodigoErro.ACESSO_NEGADO, "Seu perfil não tem permissão para acessar este recurso.");
	}

	@ExceptionHandler(Exception.class)
	public ResponseEntity<Object> handleErroInterno(Exception ex) {
		log.error("Erro não tratado", ex);
		return resposta(CodigoErro.ERRO_INTERNO, "Ocorreu um erro inesperado. Tente novamente mais tarde.");
	}

	private ResponseEntity<Object> dadosInvalidos(String detalhe, List<CampoInvalido> campos) {
		ProblemDetail problema = problema(CodigoErro.DADOS_INVALIDOS, detalhe);
		problema.setProperty("campos", campos);
		return ResponseEntity.badRequest().body(problema);
	}

	private ResponseEntity<Object> resposta(CodigoErro codigo, String detalhe) {
		return ResponseEntity.status(codigo.status()).body(problema(codigo, detalhe));
	}

	static ProblemDetail problema(CodigoErro codigo, String detalhe) {
		ProblemDetail problema = ProblemDetail.forStatusAndDetail(codigo.status(), detalhe);
		problema.setType(SEM_TIPO);
		problema.setTitle(codigo.titulo());
		problema.setInstance(caminhoDaRequisicao());
		problema.setProperty("codigo", codigo.name());
		return problema;
	}

	private static URI caminhoDaRequisicao() {
		if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes atributos) {
			return URI.create(atributos.getRequest().getRequestURI());
		}
		return null;
	}

}
