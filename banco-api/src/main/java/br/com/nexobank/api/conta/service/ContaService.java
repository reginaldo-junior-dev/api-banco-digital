package br.com.nexobank.api.conta.service;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.nexobank.api.conta.dto.ContaResponse;
import br.com.nexobank.api.conta.model.Conta;
import br.com.nexobank.api.conta.model.StatusConta;
import br.com.nexobank.api.conta.repository.ContaRepository;
import br.com.nexobank.api.shared.exception.RecursoNaoEncontradoException;
import br.com.nexobank.api.usuario.model.Usuario;

@Service
public class ContaService {

	public static final String AGENCIA = "0001";

	private final ContaRepository contaRepository;
	private final Clock clock;
	private final SecureRandom random = new SecureRandom();

	public ContaService(ContaRepository contaRepository, Clock clock) {
		this.contaRepository = contaRepository;
		this.clock = clock;
	}

	@Transactional
	public Conta abrirConta(Usuario usuario) {
		Conta conta = new Conta();
		conta.setId(UUID.randomUUID());
		conta.setUsuario(usuario);
		conta.setAgencia(AGENCIA);
		conta.setNumero(novoNumero());
		conta.setSaldo(BigDecimal.ZERO.setScale(2));
		conta.setStatus(StatusConta.ATIVA);
		conta.setCriadaEm(OffsetDateTime.now(clock));
		return contaRepository.save(conta);
	}

	@Transactional(readOnly = true)
	public ContaResponse consultar(UUID usuarioId) {
		Conta conta = buscarDoUsuario(usuarioId);
		return new ContaResponse(conta.getId(), conta.getAgencia(), conta.getNumero(), conta.getSaldo(),
				conta.getStatus(), conta.getUsuario().getNome());
	}

	@Transactional(readOnly = true)
	public Conta buscarDoUsuario(UUID usuarioId) {
		return contaRepository.findByUsuarioId(usuarioId)
				.orElseThrow(ContaService::contaNaoEncontrada);
	}

	/** Busca a conta já travada (FOR UPDATE). Precisa ser chamado dentro de uma transação. */
	@Transactional
	public Conta buscarDoUsuarioComLock(UUID usuarioId) {
		return contaRepository.findComLockByUsuarioId(usuarioId)
				.orElseThrow(ContaService::contaNaoEncontrada);
	}

	private static RecursoNaoEncontradoException contaNaoEncontrada() {
		return new RecursoNaoEncontradoException("Conta não encontrada.");
	}

	private String novoNumero() {
		String numero;
		do {
			numero = String.format("%08d", random.nextInt(100_000_000));
		} while (contaRepository.existsByNumero(numero));
		return numero;
	}

}
