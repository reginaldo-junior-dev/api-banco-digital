package br.com.nexobank.api.admin.service;

import java.util.UUID;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.nexobank.api.admin.dto.ContaAdminResponse;
import br.com.nexobank.api.conta.model.Conta;
import br.com.nexobank.api.conta.model.StatusConta;
import br.com.nexobank.api.conta.repository.ContaRepository;
import br.com.nexobank.api.shared.exception.DadosInvalidosException;
import br.com.nexobank.api.shared.exception.RecursoNaoEncontradoException;
import br.com.nexobank.api.shared.util.PaginaResponse;

@Service
public class AdminContaService {

	private final ContaRepository contaRepository;

	public AdminContaService(ContaRepository contaRepository) {
		this.contaRepository = contaRepository;
	}

	/** Sem {@code status}, lista todas; da conta mais recente para a mais antiga. */
	@Transactional(readOnly = true)
	public PaginaResponse<ContaAdminResponse> listar(StatusConta status, int pagina, int tamanho) {
		return PaginaResponse.de(contaRepository.buscarParaAdmin(status, PageRequest.of(pagina, tamanho)),
				AdminContaService::paraResponse);
	}

	/**
	 * Bloqueia (motivo obrigatório) ou desbloqueia (motivo limpo). A conta é lida com FOR UPDATE: o bloqueio espera
	 * uma operação em andamento e não sobrescreve o saldo que ela acabou de alterar.
	 */
	@Transactional
	public ContaAdminResponse alterarBloqueio(UUID contaId, boolean bloquear, String motivo) {
		if (bloquear && (motivo == null || motivo.isBlank())) {
			throw new DadosInvalidosException("motivo", "O motivo é obrigatório para bloquear a conta");
		}
		Conta conta = contaRepository.findComLockById(contaId)
				.orElseThrow(() -> new RecursoNaoEncontradoException("Conta não encontrada."));
		conta.setStatus(bloquear ? StatusConta.BLOQUEADA : StatusConta.ATIVA);
		conta.setMotivoBloqueio(bloquear ? motivo.trim() : null);
		return paraResponse(conta);
	}

	private static ContaAdminResponse paraResponse(Conta conta) {
		return new ContaAdminResponse(conta.getId(), conta.getAgencia(), conta.getNumero(),
				conta.getUsuario().getNome(), conta.getUsuario().getEmail(), conta.getSaldo(), conta.getStatus(),
				conta.getMotivoBloqueio());
	}

}
