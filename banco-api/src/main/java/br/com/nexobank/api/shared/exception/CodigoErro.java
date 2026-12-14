package br.com.nexobank.api.shared.exception;

import org.springframework.http.HttpStatus;

public enum CodigoErro {

	DADOS_INVALIDOS(HttpStatus.BAD_REQUEST, "Dados inválidos"),
	NAO_AUTENTICADO(HttpStatus.UNAUTHORIZED, "Não autenticado"),
	CREDENCIAIS_INVALIDAS(HttpStatus.UNAUTHORIZED, "Credenciais inválidas"),
	ACESSO_NEGADO(HttpStatus.FORBIDDEN, "Acesso negado"),
	EMAIL_JA_CADASTRADO(HttpStatus.CONFLICT, "E-mail já cadastrado"),
	CPF_JA_CADASTRADO(HttpStatus.CONFLICT, "CPF já cadastrado"),
	ERRO_INTERNO(HttpStatus.INTERNAL_SERVER_ERROR, "Erro interno");

	private final HttpStatus status;
	private final String titulo;

	CodigoErro(HttpStatus status, String titulo) {
		this.status = status;
		this.titulo = titulo;
	}

	public HttpStatus status() {
		return status;
	}

	public String titulo() {
		return titulo;
	}

}
