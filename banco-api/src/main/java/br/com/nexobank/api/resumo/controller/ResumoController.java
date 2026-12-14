package br.com.nexobank.api.resumo.controller;

import java.time.YearMonth;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import br.com.nexobank.api.auth.model.UsuarioAutenticado;
import br.com.nexobank.api.resumo.dto.ResumoResponse;
import br.com.nexobank.api.resumo.service.ResumoService;

@RestController
@RequestMapping("/api/v1/contas/me/resumo")
public class ResumoController {

	private final ResumoService resumoService;

	public ResumoController(ResumoService resumoService) {
		this.resumoService = resumoService;
	}

	/** {@code mes} no formato AAAA-MM; sem ele, usa o mês atual. */
	@GetMapping
	public ResumoResponse resumo(@AuthenticationPrincipal UsuarioAutenticado usuario,
			@RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM") YearMonth mes) {
		return resumoService.gerar(usuario.id(), mes);
	}

}
