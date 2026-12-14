package br.com.nexobank.api.auth.service;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.nexobank.api.auth.exception.CredenciaisInvalidasException;
import br.com.nexobank.api.auth.service.JwtService.TokenGerado;
import br.com.nexobank.api.shared.util.SenhaMaxBytesValidator;
import br.com.nexobank.api.usuario.model.Usuario;
import br.com.nexobank.api.usuario.repository.UsuarioRepository;
import br.com.nexobank.api.usuario.service.UsuarioService;

@Service
public class AuthService {

	private final UsuarioRepository usuarioRepository;
	private final PasswordEncoder passwordEncoder;
	private final JwtService jwtService;

	public AuthService(UsuarioRepository usuarioRepository, PasswordEncoder passwordEncoder, JwtService jwtService) {
		this.usuarioRepository = usuarioRepository;
		this.passwordEncoder = passwordEncoder;
		this.jwtService = jwtService;
	}

	@Transactional(readOnly = true)
	public TokenGerado login(String email, String senha) {
		// Senha acima de 72 bytes nunca foi aceita no cadastro, e o BCrypt lançaria erro: trata como credencial inválida.
		if (!SenhaMaxBytesValidator.dentroDoLimite(senha)) {
			throw new CredenciaisInvalidasException();
		}
		Usuario usuario = usuarioRepository.findByEmail(UsuarioService.normalizarEmail(email))
				.filter(u -> passwordEncoder.matches(senha, u.getSenhaHash()))
				.orElseThrow(CredenciaisInvalidasException::new);
		return jwtService.gerar(usuario);
	}

}
