package br.com.nexobank.api.chavepix.controller;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import br.com.nexobank.api.auth.model.UsuarioAutenticado;
import br.com.nexobank.api.chavepix.dto.ChavePixResponse;
import br.com.nexobank.api.chavepix.dto.ConsultaChavePixResponse;
import br.com.nexobank.api.chavepix.dto.CriarChavePixRequest;
import br.com.nexobank.api.chavepix.service.ChavePixService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/chaves-pix")
@Tag(name = "Chaves Pix", description = "Cadastro, listagem, remoção e consulta de chaves Pix (perfil CLIENTE).")
public class ChavePixController {

	private final ChavePixService chavePixService;

	public ChavePixController(ChavePixService chavePixService) {
		this.chavePixService = chavePixService;
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	@Operation(summary = "Cria uma chave Pix",
			description = "CPF e EMAIL usam os dados do próprio usuário e ALEATORIA gera um UUID: nesses tipos, "
					+ "não envie \"valor\". TELEFONE exige \"valor\" no formato +55 + DDD + 8 ou 9 dígitos. "
					+ "Máximo de 5 chaves por conta.")
	@ApiResponse(responseCode = "201", description = "Chave criada")
	@ApiResponse(responseCode = "400", description = "DADOS_INVALIDOS: tipo ausente, telefone inválido ou valor indevido")
	@ApiResponse(responseCode = "409", description = "CHAVE_PIX_JA_CADASTRADA: a chave já existe (de qualquer pessoa)")
	@ApiResponse(responseCode = "422", description = "LIMITE_CHAVES_ATINGIDO: a conta já tem 5 chaves")
	public ChavePixResponse criar(@AuthenticationPrincipal UsuarioAutenticado usuario,
			@Valid @RequestBody CriarChavePixRequest request) {
		return chavePixService.criar(usuario.id(), request.tipo(), request.valor());
	}

	@GetMapping
	@Operation(summary = "Lista as chaves do usuário")
	@ApiResponse(responseCode = "200", description = "Chaves da própria conta")
	public List<ChavePixResponse> listar(@AuthenticationPrincipal UsuarioAutenticado usuario) {
		return chavePixService.listar(usuario.id());
	}

	@DeleteMapping("/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@Operation(summary = "Apaga uma chave do usuário")
	@ApiResponse(responseCode = "204", description = "Chave apagada")
	@ApiResponse(responseCode = "404", description = "RECURSO_NAO_ENCONTRADO: chave inexistente ou de outra pessoa")
	public void apagar(@AuthenticationPrincipal UsuarioAutenticado usuario, @PathVariable UUID id) {
		chavePixService.apagar(usuario.id(), id);
	}

	@GetMapping("/consulta/{valor}")
	@Operation(summary = "Consulta uma chave antes de transferir",
			description = "Mostra os dados mascarados do titular, para conferir antes de fazer o Pix.")
	@ApiResponse(responseCode = "200", description = "Dados mascarados do titular")
	@ApiResponse(responseCode = "404", description = "CHAVE_PIX_NAO_ENCONTRADA")
	public ConsultaChavePixResponse consultar(
			@Parameter(description = "Valor da chave", example = "bruno@teste.com") @PathVariable String valor) {
		return chavePixService.consultar(valor);
	}

}
