package br.com.nexobank.api.conta.service;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;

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

	@Transactional(readOnly = true)
	public UUID buscarIdDoUsuario(UUID usuarioId) {
		return contaRepository.findIdByUsuarioId(usuarioId)
				.orElseThrow(ContaService::contaNaoEncontrada);
	}

	/**
	 * Trava as duas contas (SELECT ... FOR UPDATE) sempre em ordem crescente de id, independentemente de quem é
	 * origem ou destino. Se A→B trava A e depois B, e B→A também trava A e depois B, uma espera a outra em vez de
	 * cada uma segurar uma conta e esperar a outra (deadlock).
	 *
	 * <p>A ordem compara os UUIDs como texto hexadecimal, que é a ordem do tipo uuid do Postgres
	 * ({@link UUID#compareTo} compara com sinal e daria outra ordem).
	 *
	 * <p>As contas não podem ter sido carregadas antes nesta transação: o Hibernate devolveria o objeto já em
	 * memória, com saldo possivelmente desatualizado, em vez do lido depois do lock.
	 */
	@Transactional
	public Map<UUID, Conta> travarEmOrdem(UUID umaConta, UUID outraConta) {
		List<UUID> ordem = Stream.of(umaConta, outraConta)
				.sorted(Comparator.comparing(UUID::toString))
				.toList();
		Map<UUID, Conta> travadas = new HashMap<>();
		for (UUID id : ordem) {
			travadas.put(id, contaRepository.findComLockById(id).orElseThrow(ContaService::contaNaoEncontrada));
		}
		return travadas;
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
