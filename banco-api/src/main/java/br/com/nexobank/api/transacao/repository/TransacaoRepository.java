package br.com.nexobank.api.transacao.repository;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import br.com.nexobank.api.transacao.model.Transacao;

public interface TransacaoRepository extends JpaRepository<Transacao, UUID> {
}
