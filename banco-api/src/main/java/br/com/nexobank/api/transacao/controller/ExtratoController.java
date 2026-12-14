package br.com.nexobank.api.transacao.controller;

import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import br.com.nexobank.api.auth.model.UsuarioAutenticado;
import br.com.nexobank.api.shared.util.PaginaResponse;
import br.com.nexobank.api.transacao.dto.LancamentoExtratoResponse;
import br.com.nexobank.api.transacao.service.ExtratoService;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

@RestController
@RequestMapping("/api/v1/contas/me/extrato")
public class ExtratoController {

	private final ExtratoService extratoService;

	public ExtratoController(ExtratoService extratoService) {
		this.extratoService = extratoService;
	}

	@GetMapping
	public PaginaResponse<LancamentoExtratoResponse> extrato(@AuthenticationPrincipal UsuarioAutenticado usuario,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate inicio,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fim,
			@RequestParam(defaultValue = "0") @Min(value = 0, message = "A página deve ser maior ou igual a 0") int page,
			@RequestParam(defaultValue = "20") @Min(value = 1, message = "O tamanho deve ser entre 1 e 100")
			@Max(value = 100, message = "O tamanho deve ser entre 1 e 100") int size) {
		return extratoService.consultar(usuario.id(), inicio, fim, page, size);
	}

}
