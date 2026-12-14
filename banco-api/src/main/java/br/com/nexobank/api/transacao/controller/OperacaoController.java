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
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1")
public class OperacaoController {

	static final String IDEMPOTENCY_KEY = "Idempotency-Key";

	private final OperacaoService operacaoService;
	private final IdempotenciaService idempotenciaService;

	public OperacaoController(OperacaoService operacaoService, IdempotenciaService idempotenciaService) {
		this.operacaoService = operacaoService;
		this.idempotenciaService = idempotenciaService;
	}

	@PostMapping("/depositos")
	public ResponseEntity<TransacaoResponse> depositar(@AuthenticationPrincipal UsuarioAutenticado usuario,
			@RequestHeader(value = IDEMPOTENCY_KEY, required = false) String idempotencyKey,
			@Valid @RequestBody DepositoRequest request, HttpServletRequest http) {
		return resposta(idempotenciaService.executar(idempotencyKey, usuario.id(), http.getMethod(),
				http.getRequestURI(), request, TransacaoResponse.class, HttpStatus.CREATED,
				() -> operacaoService.depositar(usuario.id(), request.valor(), request.descricao())));
	}

	@PostMapping("/saques")
	public ResponseEntity<TransacaoResponse> sacar(@AuthenticationPrincipal UsuarioAutenticado usuario,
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
