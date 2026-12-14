package br.com.nexobank.api.categorizacao.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import br.com.nexobank.api.categorizacao.model.EventoProcessado;
import br.com.nexobank.api.categorizacao.model.EventoProcessadoId;

public interface EventoProcessadoRepository extends JpaRepository<EventoProcessado, EventoProcessadoId> {
}
