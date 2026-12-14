package br.com.nexobank.api.admin.controller;

import java.util.UUID;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import br.com.nexobank.api.admin.dto.BloqueioRequest;
import br.com.nexobank.api.admin.dto.ContaAdminResponse;
import br.com.nexobank.api.admin.service.AdminContaService;
import br.com.nexobank.api.conta.model.StatusConta;
import br.com.nexobank.api.shared.util.PaginaResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

@RestController
@RequestMapping("/api/v1/admin/contas")
@Tag(name = "Administração", description = "Gestão de contas. Exige perfil ADMIN (o admin não tem conta).")
public class AdminContaController {

	private final AdminContaService adminContaService;

	public AdminContaController(AdminContaService adminContaService) {
		this.adminContaService = adminContaService;
	}

	@GetMapping
	@Operation(summary = "Lista as contas",
			description = "Lista todas as contas, ou só as de um status, da mais recente para a mais antiga. "
					+ "Mostra o nome completo e o e-mail do titular.")
	@ApiResponse(responseCode = "200", description = "Página de contas")
	@ApiResponse(responseCode = "400", description = "DADOS_INVALIDOS: status, page ou size inválidos")
	@ApiResponse(responseCode = "403", description = "ACESSO_NEGADO: o token não é de um ADMIN")
	public PaginaResponse<ContaAdminResponse> listar(
			@Parameter(description = "Filtra por status (opcional)", example = "BLOQUEADA")
			@RequestParam(required = false) StatusConta status,
			@RequestParam(defaultValue = "0") @Min(value = 0, message = "A página deve ser maior ou igual a 0") int page,
			@RequestParam(defaultValue = "20") @Min(value = 1, message = "O tamanho deve ser entre 1 e 100")
			@Max(value = 100, message = "O tamanho deve ser entre 1 e 100") int size) {
		return adminContaService.listar(status, page, size);
	}

	@PatchMapping("/{id}/bloqueio")
	@Operation(summary = "Bloqueia ou desbloqueia uma conta",
			description = "Conta bloqueada não envia nem recebe Pix, não saca e não deposita. "
					+ "O motivo é obrigatório para bloquear e é limpo ao desbloquear.")
	@ApiResponse(responseCode = "200", description = "Conta atualizada")
	@ApiResponse(responseCode = "400", description = "DADOS_INVALIDOS: bloqueada ausente ou bloqueio sem motivo")
	@ApiResponse(responseCode = "403", description = "ACESSO_NEGADO: o token não é de um ADMIN")
	@ApiResponse(responseCode = "404", description = "RECURSO_NAO_ENCONTRADO: conta inexistente")
	public ContaAdminResponse alterarBloqueio(@PathVariable UUID id, @Valid @RequestBody BloqueioRequest request) {
		return adminContaService.alterarBloqueio(id, request.bloqueada(), request.motivo());
	}

}
