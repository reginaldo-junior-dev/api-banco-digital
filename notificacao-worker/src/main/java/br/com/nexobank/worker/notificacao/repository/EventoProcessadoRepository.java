package br.com.nexobank.worker.notificacao.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import br.com.nexobank.worker.notificacao.model.EventoProcessado;
import br.com.nexobank.worker.notificacao.model.EventoProcessadoId;

public interface EventoProcessadoRepository extends JpaRepository<EventoProcessado, EventoProcessadoId> {
}
