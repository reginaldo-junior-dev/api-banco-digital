package br.com.nexobank.api.auth.controller;

import java.time.ZoneOffset;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import br.com.nexobank.api.auth.dto.CadastroRequest;
import br.com.nexobank.api.auth.dto.CadastroResponse;
import br.com.nexobank.api.auth.dto.CadastroResponse.ContaResumo;
import br.com.nexobank.api.auth.dto.LoginRequest;
import br.com.nexobank.api.auth.dto.TokenResponse;
import br.com.nexobank.api.auth.service.AuthService;
import br.com.nexobank.api.auth.service.JwtService.TokenGerado;
import br.com.nexobank.api.usuario.model.Usuario;
import br.com.nexobank.api.usuario.service.UsuarioService;
import br.com.nexobank.api.usuario.service.UsuarioService.Cadastro;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "Autenticação", description = "Cadastro e login (rotas públicas).")
@SecurityRequirements
public class AuthController {

	private final UsuarioService usuarioService;
	private final AuthService authService;

	public AuthController(UsuarioService usuarioService, AuthService authService) {
		this.usuarioService = usuarioService;
		this.authService = authService;
	}

	@PostMapping("/cadastro")
	@ResponseStatus(HttpStatus.CREATED)
	@Operation(summary = "Cadastra um cliente",
			description = "Cria o usuário (perfil CLIENTE) e a conta ATIVA com saldo 0, na mesma transação. "
					+ "O CPF pode vir com ou sem máscara. Senha: 8+ caracteres, com letra e número (máx. 72 bytes).")
	@ApiResponse(responseCode = "201", description = "Usuário e conta criados")
	@ApiResponse(responseCode = "400", description = "DADOS_INVALIDOS: CPF inválido, senha fraca, e-mail inválido...")
	@ApiResponse(responseCode = "409", description = "EMAIL_JA_CADASTRADO ou CPF_JA_CADASTRADO")
	public CadastroResponse cadastrar(@Valid @RequestBody CadastroRequest request) {
		Cadastro cadastro = usuarioService.cadastrar(request.nome(), request.cpf(), request.email(), request.senha());
		Usuario usuario = cadastro.usuario();
		return new CadastroResponse(usuario.getId(), usuario.getNome(), usuario.getEmail(),
				new ContaResumo(cadastro.conta().getAgencia(), cadastro.conta().getNumero()));
	}

	@PostMapping("/login")
	@Operation(summary = "Faz login e devolve o token JWT",
			description = "O token vale 60 minutos. Copie o valor de \"token\" e cole no botão Authorize "
					+ "(sem a palavra Bearer). Não há refresh token nem logout.")
	@ApiResponse(responseCode = "200", description = "Token gerado")
	@ApiResponse(responseCode = "401", description = "CREDENCIAIS_INVALIDAS: e-mail ou senha inválidos")
	public TokenResponse login(@Valid @RequestBody LoginRequest request) {
		TokenGerado token = authService.login(request.email(), request.senha());
		return new TokenResponse(token.token(), "Bearer", token.expiraEm().atOffset(ZoneOffset.UTC));
	}

}
