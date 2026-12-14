package br.com.nexobank.api.transacao.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import br.com.nexobank.api.auth.model.UsuarioAutenticado;
import br.com.nexobank.api.shared.idempotencia.IdempotenciaService;
import br.com.nexobank.api.shared.idempotencia.IdempotenciaService.RespostaIdempotente;
import br.com.nexobank.api.transacao.dto.DepositoRequest;
import br.com.nexobank.api.transacao.dto.SaqueRequest;
import br.com.nexobank.api.transacao.dto.TransacaoResponse;
import br.com.nexobank.api.transacao.service.OperacaoService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Depósito e saque", description = "Operações simuladas na própria conta (perfil CLIENTE). "
		+ "Exigem o header Idempotency-Key.")
public class OperacaoController {

	static final String IDEMPOTENCY_KEY = "Idempotency-Key";
	static final String DESCRICAO_IDEMPOTENCY_KEY = "UUID gerado pelo cliente. Repetir a mesma chave com o mesmo "
			+ "corpo devolve a resposta gravada, sem executar de novo; use uma chave nova para cada operação.";
	static final String EXEMPLO_IDEMPOTENCY_KEY = "3f2b8c1e-4d5a-4b6c-9e7f-1a2b3c4d5e6f";

	private final OperacaoService operacaoService;
	private final IdempotenciaService idempotenciaService;

	public OperacaoController(OperacaoService operacaoService, IdempotenciaService idempotenciaService) {
		this.operacaoService = operacaoService;
		this.idempotenciaService = idempotenciaService;
	}

	@PostMapping("/depositos")
	@Operation(summary = "Deposita na própria conta", description = "Máximo de R$ 50.000,00 por operação.")
	@ApiResponse(responseCode = "201", description = "Depósito realizado (origem vem nula)")
	@ApiResponse(responseCode = "400", description = "DADOS_INVALIDOS ou IDEMPOTENCY_KEY_INVALIDA")
	@ApiResponse(responseCode = "422", description = "LIMITE_POR_OPERACAO_EXCEDIDO, CONTA_BLOQUEADA "
			+ "ou IDEMPOTENCY_KEY_REUTILIZADA")
	public ResponseEntity<TransacaoResponse> depositar(@AuthenticationPrincipal UsuarioAutenticado usuario,
			@Parameter(description = DESCRICAO_IDEMPOTENCY_KEY, example = EXEMPLO_IDEMPOTENCY_KEY)
			@RequestHeader(value = IDEMPOTENCY_KEY, required = false) String idempotencyKey,
			@Valid @RequestBody DepositoRequest request, HttpServletRequest http) {
		return resposta(idempotenciaService.executar(idempotencyKey, usuario.id(), http.getMethod(),
				http.getRequestURI(), request, TransacaoResponse.class, HttpStatus.CREATED,
				() -> operacaoService.depositar(usuario.id(), request.valor(), request.descricao())));
	}

	@PostMapping("/saques")
	@Operation(summary = "Saca da própria conta", description = "Máximo de R$ 2.000,00 por operação.")
	@ApiResponse(responseCode = "201", description = "Saque realizado (destino vem nulo)")
	@ApiResponse(responseCode = "400", description = "DADOS_INVALIDOS ou IDEMPOTENCY_KEY_INVALIDA")
	@ApiResponse(responseCode = "422", description = "LIMITE_POR_OPERACAO_EXCEDIDO, CONTA_BLOQUEADA, "
			+ "SALDO_INSUFICIENTE ou IDEMPOTENCY_KEY_REUTILIZADA")
	public ResponseEntity<TransacaoResponse> sacar(@AuthenticationPrincipal UsuarioAutenticado usuario,
			@Parameter(description = DESCRICAO_IDEMPOTENCY_KEY, example = EXEMPLO_IDEMPOTENCY_KEY)
			@RequestHeader(value = IDEMPOTENCY_KEY, required = false) String idempotencyKey,
			@Valid @RequestBody SaqueRequest request, HttpServletRequest http) {
		return resposta(idempotenciaService.executar(idempotencyKey, usuario.id(), http.getMethod(),
				http.getRequestURI(), request, TransacaoResponse.class, HttpStatus.CREATED,
				() -> operacaoService.sacar(usuario.id(), request.valor())));
	}

	private static ResponseEntity<TransacaoResponse> resposta(RespostaIdempotente<TransacaoResponse> resposta) {
		return ResponseEntity.status(resposta.status()).body(resposta.corpo());
	}

}
