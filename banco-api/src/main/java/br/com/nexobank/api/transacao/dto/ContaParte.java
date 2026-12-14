package br.com.nexobank.api.transacao.dto;

import br.com.nexobank.api.conta.model.Conta;
import br.com.nexobank.api.shared.util.Mascaras;

/** Origem ou destino de uma transação, com titular e número da conta mascarados. */
public record ContaParte(String titular, String agencia, String conta) {

	public static ContaParte de(Conta conta) {
		return conta == null ? null
				: new ContaParte(Mascaras.titular(conta.getUsuario().getNome()), conta.getAgencia(),
						Mascaras.conta(conta.getNumero()));
	}

}
