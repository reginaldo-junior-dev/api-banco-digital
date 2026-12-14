package br.com.nexobank.api.conta.controller;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import br.com.nexobank.api.auth.model.UsuarioAutenticado;
import br.com.nexobank.api.conta.dto.ContaResponse;
import br.com.nexobank.api.conta.service.ContaService;

@RestController
@RequestMapping("/api/v1/contas")
public class ContaController {

	private final ContaService contaService;

	public ContaController(ContaService contaService) {
		this.contaService = contaService;
	}

	@GetMapping("/me")
	public ContaResponse minhaConta(@AuthenticationPrincipal UsuarioAutenticado usuario) {
		return contaService.consultar(usuario.id());
	}

}
