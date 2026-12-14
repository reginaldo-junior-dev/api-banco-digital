package br.com.nexobank.worker.notificacao.repository;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import br.com.nexobank.worker.notificacao.model.Notificacao;

public interface NotificacaoRepository extends JpaRepository<Notificacao, UUID> {

	boolean existsByEventoIdAndLancamentoId(UUID eventoId, UUID lancamentoId);

	List<Notificacao> findByEventoId(UUID eventoId);

}
