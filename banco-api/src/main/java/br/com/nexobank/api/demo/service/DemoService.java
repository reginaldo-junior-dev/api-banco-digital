package br.com.nexobank.api.demo.service;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import br.com.nexobank.api.chavepix.model.TipoChavePix;
import br.com.nexobank.api.chavepix.repository.ChavePixRepository;
import br.com.nexobank.api.chavepix.service.ChavePixService;
import br.com.nexobank.api.config.NexoDemoProperties;
import br.com.nexobank.api.shared.exception.NegocioException;
import br.com.nexobank.api.transacao.service.OperacaoService;
import br.com.nexobank.api.usuario.model.Usuario;
import br.com.nexobank.api.usuario.repository.UsuarioRepository;
import br.com.nexobank.api.usuario.service.UsuarioService;

/**
 * Usuários da demonstração pública (seção 16.3). A criação usa os services normais (cadastro, depósito e chave
 * Pix), então extrato, outbox e eventos ficam consistentes com uma operação real.
 */
@Service
public class DemoService {

	static final String DESCRICAO_SALDO_INICIAL = "Saldo inicial da demonstração";
	static final String DESCRICAO_AJUSTE = "Ajuste diário da demonstração";
	static final List<UsuarioDemo> USUARIOS = List.of(
			new UsuarioDemo("Ana Demo", "62880919959", "ana@demo.nexobank.dev", new BigDecimal("5000.00")),
			new UsuarioDemo("Bruno Demo", "10480800138", "bruno@demo.nexobank.dev", new BigDecimal("1000.00")));

	private static final Logger log = LoggerFactory.getLogger(DemoService.class);

	private final UsuarioService usuarioService;
	private final UsuarioRepository usuarioRepository;
	private final OperacaoService operacaoService;
	private final ChavePixService chavePixService;
	private final ChavePixRepository chavePixRepository;
	private final NexoDemoProperties demo;

	public DemoService(UsuarioService usuarioService, UsuarioRepository usuarioRepository,
			OperacaoService operacaoService, ChavePixService chavePixService, ChavePixRepository chavePixRepository,
			NexoDemoProperties demo) {
		this.usuarioService = usuarioService;
		this.usuarioRepository = usuarioRepository;
		this.operacaoService = operacaoService;
		this.chavePixService = chavePixService;
		this.chavePixRepository = chavePixRepository;
		this.demo = demo;
	}

	/**
	 * Cria os usuários que ainda não existem (cadastro → depósito do saldo inicial → chave EMAIL). Rodar de novo não
	 * duplica nada. Uma falha num usuário (ex.: CPF já usado por um visitante) é registrada e não derruba a aplicação.
	 */
	public void criarUsuariosSeNaoExistirem() {
		for (UsuarioDemo demoUsuario : USUARIOS) {
			try {
				criarSeNaoExistir(demoUsuario);
			} catch (NegocioException e) {
				log.warn("Usuário de demonstração {} não foi criado: {}", demoUsuario.email(), e.getMessage());
			}
		}
	}

	/** Devolve os saldos de Ana e Bruno aos valores iniciais com um lançamento de ajuste (seção 16.3). */
	public void resetarSaldos() {
		for (UsuarioDemo demoUsuario : USUARIOS) {
			usuarioRepository.findByEmail(demoUsuario.email()).ifPresent(usuario -> operacaoService
					.ajustarSaldo(usuario.getId(), demoUsuario.saldoInicial(), DESCRICAO_AJUSTE)
					.ifPresent(ajuste -> log.info("Saldo de {} ajustado para {}", demoUsuario.email(),
							demoUsuario.saldoInicial())));
		}
	}

	private void criarSeNaoExistir(UsuarioDemo demoUsuario) {
		UUID usuarioId = usuarioRepository.findByEmail(demoUsuario.email())
				.map(Usuario::getId)
				.orElseGet(() -> {
					UUID id = usuarioService.cadastrar(demoUsuario.nome(), demoUsuario.cpf(), demoUsuario.email(),
							demo.senha()).usuario().getId();
					operacaoService.depositar(id, demoUsuario.saldoInicial(), DESCRICAO_SALDO_INICIAL);
					log.info("Usuário de demonstração {} criado", demoUsuario.email());
					return id;
				});
		if (!chavePixRepository.existsByValor(demoUsuario.email())) {
			chavePixService.criar(usuarioId, TipoChavePix.EMAIL, null);
		}
	}

	record UsuarioDemo(String nome, String cpf, String email, BigDecimal saldoInicial) {
	}

}
