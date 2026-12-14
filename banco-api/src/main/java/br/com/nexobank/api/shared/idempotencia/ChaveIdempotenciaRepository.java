package br.com.nexobank.api.shared.idempotencia;

import java.time.OffsetDateTime;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface ChaveIdempotenciaRepository extends JpaRepository<ChaveIdempotencia, ChaveIdempotenciaId> {

	@Modifying
	@Query("delete from ChaveIdempotencia c where c.criadaEm < :limite")
	int deleteByCriadaEmBefore(OffsetDateTime limite);

}
