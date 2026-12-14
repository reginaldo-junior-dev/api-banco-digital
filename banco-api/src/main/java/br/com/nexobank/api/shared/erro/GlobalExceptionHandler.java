package br.com.nexobank.api.shared.erro;

import java.util.ArrayList;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.TypeMismatchException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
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

	@ExceptionHandler(Exception.class)
	public ResponseEntity<Object> handleErroInterno(Exception ex) {
		log.error("Erro não tratado", ex);
		ProblemDetail problema = problema(HttpStatus.INTERNAL_SERVER_ERROR, "Erro interno",
				"Ocorreu um erro inesperado. Tente novamente mais tarde.", CodigoErro.ERRO_INTERNO);
		return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(problema);
	}

	private ResponseEntity<Object> dadosInvalidos(String detalhe, List<CampoInvalido> campos) {
		ProblemDetail problema = problema(HttpStatus.BAD_REQUEST, "Dados inválidos", detalhe,
				CodigoErro.DADOS_INVALIDOS);
		problema.setProperty("campos", campos);
		return ResponseEntity.badRequest().body(problema);
	}

	static ProblemDetail problema(HttpStatus status, String titulo, String detalhe, CodigoErro codigo) {
		ProblemDetail problema = ProblemDetail.forStatusAndDetail(status, detalhe);
		problema.setTitle(titulo);
		problema.setProperty("codigo", codigo.name());
		return problema;
	}

}
