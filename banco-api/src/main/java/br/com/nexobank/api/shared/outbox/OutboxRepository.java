package br.com.nexobank.api.shared.outbox;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface OutboxRepository extends JpaRepository<OutboxEvento, UUID> {

	/**
	 * Até 50 pendentes, do mais antigo para o mais novo. FOR UPDATE SKIP LOCKED: se houver mais de uma instância
	 * do publisher, cada uma pega linhas diferentes (as travadas por outra são puladas, sem esperar).
	 */
	@Query(value = """
			select * from outbox_evento
			where publicado_em is null
			order by criado_em
			limit 50
			for update skip locked
			""", nativeQuery = true)
	List<OutboxEvento> buscarPendentesParaPublicar();

}
