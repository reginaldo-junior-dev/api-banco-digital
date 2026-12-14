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
import br.com.nexobank.api.transacao.dto.PixRequest;
import br.com.nexobank.api.transacao.dto.TransacaoResponse;
import br.com.nexobank.api.transacao.service.PixService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/transferencias")
public class PixController {

	private final PixService pixService;
	private final IdempotenciaService idempotenciaService;

	public PixController(PixService pixService, IdempotenciaService idempotenciaService) {
		this.pixService = pixService;
		this.idempotenciaService = idempotenciaService;
	}

	@PostMapping("/pix")
	public ResponseEntity<TransacaoResponse> transferir(@AuthenticationPrincipal UsuarioAutenticado usuario,
			@RequestHeader(value = OperacaoController.IDEMPOTENCY_KEY, required = false) String idempotencyKey,
			@Valid @RequestBody PixRequest request, HttpServletRequest http) {
		RespostaIdempotente<TransacaoResponse> resposta = idempotenciaService.executar(idempotencyKey, usuario.id(),
				http.getMethod(), http.getRequestURI(), request, TransacaoResponse.class, HttpStatus.CREATED,
				() -> pixService.transferir(usuario.id(), request.chaveDestino(), request.valor(),
						request.descricao()));
		return ResponseEntity.status(resposta.status()).body(resposta.corpo());
	}

}
