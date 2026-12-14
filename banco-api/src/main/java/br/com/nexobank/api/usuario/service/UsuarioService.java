package br.com.nexobank.api.usuario.service;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Locale;
import java.util.UUID;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.nexobank.api.conta.model.Conta;
import br.com.nexobank.api.conta.service.ContaService;
import br.com.nexobank.api.shared.util.CpfValidator;
import br.com.nexobank.api.usuario.exception.CpfJaCadastradoException;
import br.com.nexobank.api.usuario.exception.EmailJaCadastradoException;
import br.com.nexobank.api.usuario.model.Perfil;
import br.com.nexobank.api.usuario.model.Usuario;
import br.com.nexobank.api.usuario.repository.UsuarioRepository;

@Service
public class UsuarioService {

	private final UsuarioRepository usuarioRepository;
	private final ContaService contaService;
	private final PasswordEncoder passwordEncoder;
	private final Clock clock;

	public UsuarioService(UsuarioRepository usuarioRepository, ContaService contaService,
			PasswordEncoder passwordEncoder, Clock clock) {
		this.usuarioRepository = usuarioRepository;
		this.contaService = contaService;
		this.passwordEncoder = passwordEncoder;
		this.clock = clock;
	}

	/** Cria o usuário (perfil CLIENTE) e a conta ATIVA com saldo 0, na mesma transação. */
	@Transactional
	public Cadastro cadastrar(String nome, String cpf, String email, String senha) {
		String emailNormalizado = normalizarEmail(email);
		String cpfNormalizado = CpfValidator.normalizar(cpf);

		if (usuarioRepository.existsByEmail(emailNormalizado)) {
			throw new EmailJaCadastradoException();
		}
		if (usuarioRepository.existsByCpf(cpfNormalizado)) {
			throw new CpfJaCadastradoException();
		}

		Usuario usuario = salvar(nome.trim(), cpfNormalizado, emailNormalizado, senha, Perfil.CLIENTE);
		return new Cadastro(usuario, contaService.abrirConta(usuario));
	}

	@Transactional
	public Usuario criarAdminSeNaoExistir(String email, String senha) {
		String emailNormalizado = normalizarEmail(email);
		return usuarioRepository.findByEmail(emailNormalizado)
				.orElseGet(() -> salvar("Administrador", null, emailNormalizado, senha, Perfil.ADMIN));
	}

	public static String normalizarEmail(String email) {
		return email.trim().toLowerCase(Locale.ROOT);
	}

	private Usuario salvar(String nome, String cpf, String email, String senha, Perfil perfil) {
		Usuario usuario = new Usuario();
		usuario.setId(UUID.randomUUID());
		usuario.setNome(nome);
		usuario.setCpf(cpf);
		usuario.setEmail(email);
		usuario.setSenhaHash(passwordEncoder.encode(senha));
		usuario.setPerfil(perfil);
		usuario.setCriadoEm(OffsetDateTime.now(clock));
		return usuarioRepository.save(usuario);
	}

	public record Cadastro(Usuario usuario, Conta conta) {
	}

}
