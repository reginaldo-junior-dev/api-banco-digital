package br.com.nexobank.api.transacao.controller;

import java.time.LocalDate;
import java.util.UUID;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import br.com.nexobank.api.auth.model.UsuarioAutenticado;
import br.com.nexobank.api.shared.util.PaginaResponse;
import br.com.nexobank.api.transacao.dto.AlterarCategoriaRequest;
import br.com.nexobank.api.transacao.dto.LancamentoExtratoResponse;
import br.com.nexobank.api.transacao.service.ExtratoService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

@RestController
@RequestMapping("/api/v1/contas/me/extrato")
@Tag(name = "Extrato", description = "Lançamentos da própria conta e recategorização (perfil CLIENTE).")
public class ExtratoController {

	private final ExtratoService extratoService;

	public ExtratoController(ExtratoService extratoService) {
		this.extratoService = extratoService;
	}

	@GetMapping
	@Operation(summary = "Consulta o extrato",
			description = "Mais recente primeiro. Sem datas, mostra os últimos 30 dias (contando hoje). "
					+ "Datas no formato AAAA-MM-DD, horário de Brasília, inclusivas; intervalo máximo de 90 dias. "
					+ "A categoria é preenchida alguns segundos depois da operação.")
	@ApiResponse(responseCode = "200", description = "Página de lançamentos")
	@ApiResponse(responseCode = "400", description = "DADOS_INVALIDOS: datas, intervalo, page ou size inválidos")
	public PaginaResponse<LancamentoExtratoResponse> extrato(@AuthenticationPrincipal UsuarioAutenticado usuario,
			@Parameter(description = "Data inicial (opcional)", example = "2026-12-01")
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate inicio,
			@Parameter(description = "Data final (opcional)", example = "2026-12-31")
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fim,
			@RequestParam(defaultValue = "0") @Min(value = 0, message = "A página deve ser maior ou igual a 0") int page,
			@RequestParam(defaultValue = "20") @Min(value = 1, message = "O tamanho deve ser entre 1 e 100")
			@Max(value = 100, message = "O tamanho deve ser entre 1 e 100") int size) {
		return extratoService.consultar(usuario.id(), inicio, fim, page, size);
	}

	@PatchMapping("/{lancamentoId}/categoria")
	@Operation(summary = "Altera a categoria de um lançamento de débito",
			description = "Só para débitos da própria conta. A categoria escolhida pelo usuário (origem USUARIO) "
					+ "nunca é sobrescrita pela categorização automática.")
	@ApiResponse(responseCode = "200", description = "Lançamento atualizado")
	@ApiResponse(responseCode = "400", description = "DADOS_INVALIDOS: categoria ausente, desconhecida, RECEITA ou SAQUE")
	@ApiResponse(responseCode = "404", description = "RECURSO_NAO_ENCONTRADO: lançamento inexistente ou de outra conta")
	@ApiResponse(responseCode = "422", description = "CATEGORIA_NAO_EDITAVEL: lançamento de crédito")
	public LancamentoExtratoResponse alterarCategoria(@AuthenticationPrincipal UsuarioAutenticado usuario,
			@PathVariable UUID lancamentoId, @Valid @RequestBody AlterarCategoriaRequest request) {
		return extratoService.alterarCategoria(usuario.id(), lancamentoId, request.categoria());
	}

}
