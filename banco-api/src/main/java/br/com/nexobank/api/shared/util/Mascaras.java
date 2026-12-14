package br.com.nexobank.api.shared.util;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public final class Mascaras {

	private static final Set<String> PARTICULAS = Set.of("de", "da", "do", "dos", "das", "e");

	private Mascaras() {
	}

	/**
	 * Primeiro nome completo + iniciais dos demais com ponto, ignorando partículas.
	 * Ex.: "Maria da Silva Souza" → "Maria S. S.".
	 */
	public static String titular(String nome) {
		String[] partes = nome.trim().split("\\s+");
		List<String> resultado = new ArrayList<>();
		resultado.add(partes[0]);
		for (int i = 1; i < partes.length; i++) {
			if (!PARTICULAS.contains(partes[i].toLowerCase(Locale.ROOT))) {
				resultado.add(partes[i].substring(0, 1).toUpperCase(Locale.ROOT) + ".");
			}
		}
		return String.join(" ", resultado);
	}

	/** CPF só com dígitos → "***.456.789-**". */
	public static String documento(String cpf) {
		return "***." + cpf.substring(3, 6) + "." + cpf.substring(6, 9) + "-**";
	}

	/** Número da conta → "****5678". */
	public static String conta(String numero) {
		return "****" + numero.substring(numero.length() - 4);
	}

}
