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

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

	private final UsuarioService usuarioService;
	private final AuthService authService;

	public AuthController(UsuarioService usuarioService, AuthService authService) {
		this.usuarioService = usuarioService;
		this.authService = authService;
	}

	@PostMapping("/cadastro")
	@ResponseStatus(HttpStatus.CREATED)
	public CadastroResponse cadastrar(@Valid @RequestBody CadastroRequest request) {
		Cadastro cadastro = usuarioService.cadastrar(request.nome(), request.cpf(), request.email(), request.senha());
		Usuario usuario = cadastro.usuario();
		return new CadastroResponse(usuario.getId(), usuario.getNome(), usuario.getEmail(),
				new ContaResumo(cadastro.conta().getAgencia(), cadastro.conta().getNumero()));
	}

	@PostMapping("/login")
	public TokenResponse login(@Valid @RequestBody LoginRequest request) {
		TokenGerado token = authService.login(request.email(), request.senha());
		return new TokenResponse(token.token(), "Bearer", token.expiraEm().atOffset(ZoneOffset.UTC));
	}

}
