package br.com.nexobank.api.shared.exception;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpInputMessage;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.context.request.WebRequest;

class GlobalExceptionHandlerTest {

	private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

	@Test
	void validacaoDeCamposViraDadosInvalidosComCampos() throws Exception {
		BeanPropertyBindingResult binding = new BeanPropertyBindingResult(new Object(), "requisicao");
		binding.addError(new FieldError("requisicao", "valor", "deve ser maior que zero"));
		MethodParameter parametro = new MethodParameter(
				GlobalExceptionHandlerTest.class.getDeclaredMethod("metodoFicticio", String.class), 0);

		ResponseEntity<Object> resposta = handler.handleMethodArgumentNotValid(
				new MethodArgumentNotValidException(parametro, binding), new HttpHeaders(),
				HttpStatus.BAD_REQUEST, mock(WebRequest.class));

		ProblemDetail problema = (ProblemDetail) resposta.getBody();
		assertThat(resposta.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
		assertThat(problema.getProperties()).containsEntry("codigo", "DADOS_INVALIDOS");
		assertThat(problema.getProperties()).containsEntry("campos",
				List.of(new CampoInvalido("valor", "deve ser maior que zero")));
	}

	@Test
	void jsonMalformadoViraDadosInvalidos() {
		ResponseEntity<Object> resposta = handler.handleHttpMessageNotReadable(
				new HttpMessageNotReadableException("json ruim", mock(HttpInputMessage.class)), new HttpHeaders(),
				HttpStatus.BAD_REQUEST, mock(WebRequest.class));

		ProblemDetail problema = (ProblemDetail) resposta.getBody();
		assertThat(resposta.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
		assertThat(problema.getProperties()).containsEntry("codigo", "DADOS_INVALIDOS");
		assertThat(problema.getProperties()).containsKey("campos");
	}

	@Test
	void erroNaoTratadoViraErroInternoSemDetalhesTecnicos() {
		ResponseEntity<Object> resposta = handler.handleErroInterno(new IllegalStateException("segredo interno"));

		ProblemDetail problema = (ProblemDetail) resposta.getBody();
		assertThat(resposta.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
		assertThat(problema.getProperties()).containsEntry("codigo", "ERRO_INTERNO");
		assertThat(problema.getDetail()).doesNotContain("segredo interno");
	}

	@SuppressWarnings("unused")
	private void metodoFicticio(String argumento) {
	}

}
