package br.com.nexobank.api.conta.repository;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import br.com.nexobank.api.conta.model.Conta;
import jakarta.persistence.LockModeType;

public interface ContaRepository extends JpaRepository<Conta, UUID> {

	Optional<Conta> findByUsuarioId(UUID usuarioId);

	/** SELECT ... FOR UPDATE: segura a linha da conta até o fim da transação (seção 7.1). */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select c from Conta c where c.usuario.id = :usuarioId")
	Optional<Conta> findComLockByUsuarioId(UUID usuarioId);

	boolean existsByNumero(String numero);

}
