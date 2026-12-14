package br.com.nexobank.api.shared.exception;

import org.springframework.http.HttpStatus;

public enum CodigoErro {

	DADOS_INVALIDOS(HttpStatus.BAD_REQUEST, "Dados inválidos"),
	IDEMPOTENCY_KEY_INVALIDA(HttpStatus.BAD_REQUEST, "Idempotency-Key inválida"),
	NAO_AUTENTICADO(HttpStatus.UNAUTHORIZED, "Não autenticado"),
	CREDENCIAIS_INVALIDAS(HttpStatus.UNAUTHORIZED, "Credenciais inválidas"),
	ACESSO_NEGADO(HttpStatus.FORBIDDEN, "Acesso negado"),
	RECURSO_NAO_ENCONTRADO(HttpStatus.NOT_FOUND, "Recurso não encontrado"),
	CHAVE_PIX_NAO_ENCONTRADA(HttpStatus.NOT_FOUND, "Chave Pix não encontrada"),
	EMAIL_JA_CADASTRADO(HttpStatus.CONFLICT, "E-mail já cadastrado"),
	CPF_JA_CADASTRADO(HttpStatus.CONFLICT, "CPF já cadastrado"),
	CHAVE_PIX_JA_CADASTRADA(HttpStatus.CONFLICT, "Chave Pix já cadastrada"),
	LIMITE_CHAVES_ATINGIDO(HttpStatus.UNPROCESSABLE_CONTENT, "Limite de chaves atingido"),
	SALDO_INSUFICIENTE(HttpStatus.UNPROCESSABLE_CONTENT, "Saldo insuficiente"),
	LIMITE_POR_OPERACAO_EXCEDIDO(HttpStatus.UNPROCESSABLE_CONTENT, "Limite por operação excedido"),
	LIMITE_NOTURNO_EXCEDIDO(HttpStatus.UNPROCESSABLE_CONTENT, "Limite noturno excedido"),
	LIMITE_DIARIO_EXCEDIDO(HttpStatus.UNPROCESSABLE_CONTENT, "Limite diário excedido"),
	CONTA_BLOQUEADA(HttpStatus.UNPROCESSABLE_CONTENT, "Conta bloqueada"),
	CONTA_DESTINO_INDISPONIVEL(HttpStatus.UNPROCESSABLE_CONTENT, "Conta de destino indisponível"),
	TRANSFERENCIA_PARA_PROPRIA_CONTA(HttpStatus.UNPROCESSABLE_CONTENT, "Transferência para a própria conta"),
	CATEGORIA_NAO_EDITAVEL(HttpStatus.UNPROCESSABLE_CONTENT, "Categoria não editável"),
	IDEMPOTENCY_KEY_REUTILIZADA(HttpStatus.UNPROCESSABLE_CONTENT, "Idempotency-Key reutilizada"),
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
