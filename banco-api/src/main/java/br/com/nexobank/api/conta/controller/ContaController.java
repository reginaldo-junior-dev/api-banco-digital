package br.com.nexobank.api.conta.controller;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import br.com.nexobank.api.auth.model.UsuarioAutenticado;
import br.com.nexobank.api.conta.dto.ContaResponse;
import br.com.nexobank.api.conta.service.ContaService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/api/v1/contas")
@Tag(name = "Conta", description = "Dados da conta do usuário logado (perfil CLIENTE).")
public class ContaController {

	private final ContaService contaService;

	public ContaController(ContaService contaService) {
		this.contaService = contaService;
	}

	@GetMapping("/me")
	@Operation(summary = "Consulta a própria conta", description = "Agência, número, saldo, status e titular.")
	@ApiResponse(responseCode = "200", description = "Dados da conta")
	@ApiResponse(responseCode = "403", description = "ACESSO_NEGADO: o admin não tem conta")
	public ContaResponse minhaConta(@AuthenticationPrincipal UsuarioAutenticado usuario) {
		return contaService.consultar(usuario.id());
	}

}
