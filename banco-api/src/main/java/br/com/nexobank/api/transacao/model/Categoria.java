package br.com.nexobank.api.transacao.model;

import java.util.EnumSet;
import java.util.Set;

/**
 * Categorias de lançamento (seção 8.3). O usuário e a IA só podem atribuir as 10 primeiras;
 * RECEITA e SAQUE são definidas por regra.
 */
public enum Categoria {

	ALIMENTACAO("Alimentação"),
	TRANSPORTE("Transporte"),
	MORADIA("Moradia"),
	CONTAS("Contas"),
	SAUDE("Saúde"),
	EDUCACAO("Educação"),
	LAZER("Lazer"),
	COMPRAS("Compras"),
	TRANSFERENCIA_PESSOAL("Transferência pessoal"),
	OUTROS("Outros"),
	RECEITA("Receita"),
	SAQUE("Saque");

	private static final Set<Categoria> ATRIBUIVEIS = EnumSet.range(ALIMENTACAO, OUTROS);

	private final String nome;

	Categoria(String nome) {
		this.nome = nome;
	}

	/** Nome para textos lidos por pessoas (ex.: "Alimentação"). */
	public String nome() {
		return nome;
	}

	public boolean atribuivel() {
		return ATRIBUIVEIS.contains(this);
	}

	public static Set<Categoria> atribuiveis() {
		return ATRIBUIVEIS;
	}

}
