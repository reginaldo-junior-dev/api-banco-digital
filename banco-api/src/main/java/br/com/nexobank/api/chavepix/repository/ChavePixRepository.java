package br.com.nexobank.api.chavepix.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import br.com.nexobank.api.chavepix.model.ChavePix;

public interface ChavePixRepository extends JpaRepository<ChavePix, UUID> {

	long countByContaId(UUID contaId);

	boolean existsByValor(String valor);

	List<ChavePix> findByContaIdOrderByCriadaEm(UUID contaId);

	Optional<ChavePix> findByIdAndContaId(UUID id, UUID contaId);

	/** Traz conta e titular junto, para a consulta mascarada. */
	@Query("select c from ChavePix c join fetch c.conta ct join fetch ct.usuario where c.valor = :valor")
	Optional<ChavePix> findComTitularByValor(String valor);

	/** Só o id da conta dona da chave: o Pix não carrega a conta antes do lock. */
	@Query("select c.conta.id from ChavePix c where c.valor = :valor")
	Optional<UUID> findContaIdByValor(String valor);

}
