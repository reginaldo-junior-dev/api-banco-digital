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
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/api/v1/contas/me/resumo")
@Tag(name = "Resumo mensal", description = "Totais do mês por categoria e análise em texto (perfil CLIENTE).")
public class ResumoController {

	private final ResumoService resumoService;

	public ResumoController(ResumoService resumoService) {
		this.resumoService = resumoService;
	}

	@GetMapping
	@Operation(summary = "Consulta o resumo de um mês",
			description = "Entradas, saídas por categoria (com percentual) e uma análise em texto. Com a IA "
					+ "ligada, a análise é gerada pela IA; sem ela, por template. A análise fica em cache e só é "
					+ "gerada de novo quando algum lançamento do mês muda.")
	@ApiResponse(responseCode = "200", description = "Resumo do mês")
	@ApiResponse(responseCode = "400", description = "DADOS_INVALIDOS: mês futuro ou formato inválido")
	public ResumoResponse resumo(@AuthenticationPrincipal UsuarioAutenticado usuario,
			@Parameter(description = "Mês no formato AAAA-MM (opcional; sem ele, usa o mês atual)",
					example = "2026-12")
			@RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM") YearMonth mes) {
		return resumoService.gerar(usuario.id(), mes);
	}

}
