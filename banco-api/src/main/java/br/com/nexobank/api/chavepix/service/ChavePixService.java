package br.com.nexobank.api.chavepix.service;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.nexobank.api.chavepix.dto.ChavePixResponse;
import br.com.nexobank.api.chavepix.dto.ConsultaChavePixResponse;
import br.com.nexobank.api.chavepix.exception.ChavePixJaCadastradaException;
import br.com.nexobank.api.chavepix.exception.ChavePixNaoEncontradaException;
import br.com.nexobank.api.chavepix.exception.LimiteChavesAtingidoException;
import br.com.nexobank.api.chavepix.model.ChavePix;
import br.com.nexobank.api.chavepix.model.TipoChavePix;
import br.com.nexobank.api.chavepix.repository.ChavePixRepository;
import br.com.nexobank.api.conta.model.Conta;
import br.com.nexobank.api.conta.service.ContaService;
import br.com.nexobank.api.shared.exception.DadosInvalidosException;
import br.com.nexobank.api.shared.exception.RecursoNaoEncontradoException;
import br.com.nexobank.api.shared.util.FusoHorario;
import br.com.nexobank.api.shared.util.Mascaras;
import br.com.nexobank.api.usuario.model.Usuario;

@Service
public class ChavePixService {

	static final int LIMITE_POR_CONTA = 5;
	private static final Pattern TELEFONE = Pattern.compile("^\\+55\\d{2}\\d{8,9}$");

	private final ChavePixRepository chavePixRepository;
	private final ContaService contaService;
	private final Clock clock;

	public ChavePixService(ChavePixRepository chavePixRepository, ContaService contaService, Clock clock) {
		this.chavePixRepository = chavePixRepository;
		this.contaService = contaService;
		this.clock = clock;
	}

	@Transactional
	public ChavePixResponse criar(UUID usuarioId, TipoChavePix tipo, String valorInformado) {
		validarValorInformado(tipo, valorInformado);

		// O lock da conta serializa criações simultâneas, para o limite de 5 chaves valer.
		Conta conta = contaService.buscarDoUsuarioComLock(usuarioId);
		if (chavePixRepository.countByContaId(conta.getId()) >= LIMITE_POR_CONTA) {
			throw new LimiteChavesAtingidoException(LIMITE_POR_CONTA);
		}

		String valor = valorDaChave(tipo, valorInformado, conta.getUsuario());
		if (chavePixRepository.existsByValor(valor)) {
			throw new ChavePixJaCadastradaException();
		}

		ChavePix chave = new ChavePix();
		chave.setId(UUID.randomUUID());
		chave.setConta(conta);
		chave.setTipo(tipo);
		chave.setValor(valor);
		chave.setCriadaEm(OffsetDateTime.now(clock));
		try {
			chavePixRepository.saveAndFlush(chave);
		} catch (DataIntegrityViolationException e) {
			// Outra pessoa cadastrou o mesmo valor entre a checagem e a gravação.
			throw new ChavePixJaCadastradaException();
		}
		return paraResponse(chave);
	}

	@Transactional(readOnly = true)
	public List<ChavePixResponse> listar(UUID usuarioId) {
		Conta conta = contaService.buscarDoUsuario(usuarioId);
		return chavePixRepository.findByContaIdOrderByCriadaEm(conta.getId()).stream()
				.map(ChavePixService::paraResponse)
				.toList();
	}

	@Transactional
	public void apagar(UUID usuarioId, UUID chaveId) {
		Conta conta = contaService.buscarDoUsuario(usuarioId);
		ChavePix chave = chavePixRepository.findByIdAndContaId(chaveId, conta.getId())
				.orElseThrow(() -> new RecursoNaoEncontradoException("Chave Pix não encontrada."));
		chavePixRepository.delete(chave);
	}

	@Transactional(readOnly = true)
	public ConsultaChavePixResponse consultar(String valor) {
		ChavePix chave = chavePixRepository.findComTitularByValor(valor.trim())
				.orElseThrow(ChavePixNaoEncontradaException::new);
		Conta conta = chave.getConta();
		Usuario titular = conta.getUsuario();
		return new ConsultaChavePixResponse(Mascaras.titular(titular.getNome()), Mascaras.documento(titular.getCpf()),
				conta.getAgencia(), Mascaras.conta(conta.getNumero()));
	}

	private static void validarValorInformado(TipoChavePix tipo, String valor) {
		boolean informado = valor != null && !valor.isBlank();
		if (tipo == TipoChavePix.TELEFONE) {
			if (!informado || !TELEFONE.matcher(valor.trim()).matches()) {
				throw new DadosInvalidosException("valor",
						"Telefone deve estar no formato +55 + DDD + 8 ou 9 dígitos, ex.: +5521999998888");
			}
		} else if (informado) {
			throw new DadosInvalidosException("valor", "Não informe o valor para chaves do tipo " + tipo);
		}
	}

	private static String valorDaChave(TipoChavePix tipo, String valorInformado, Usuario usuario) {
		return switch (tipo) {
			case CPF -> usuario.getCpf();
			case EMAIL -> usuario.getEmail();
			case TELEFONE -> valorInformado.trim();
			case ALEATORIA -> UUID.randomUUID().toString();
		};
	}

	private static ChavePixResponse paraResponse(ChavePix chave) {
		return new ChavePixResponse(chave.getId(), chave.getTipo(), chave.getValor(),
				FusoHorario.emUtc(chave.getCriadaEm()));
	}

}
