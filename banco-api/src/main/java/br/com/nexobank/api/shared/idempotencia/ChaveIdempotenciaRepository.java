package br.com.nexobank.api.shared.idempotencia;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ChaveIdempotenciaRepository extends JpaRepository<ChaveIdempotencia, ChaveIdempotenciaId> {
}
