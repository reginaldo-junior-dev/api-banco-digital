package br.com.nexobank.api;

import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Gera dados únicos por teste, para que os testes não colidam no banco compartilhado.
 */
public final class DadosTeste {

	private DadosTeste() {
	}

	public static String cpfValido() {
		int[] d = new int[11];
		do {
			for (int i = 0; i < 9; i++) {
				d[i] = ThreadLocalRandom.current().nextInt(10);
			}
		} while (todosIguais(d));
		d[9] = digito(d, 9);
		d[10] = digito(d, 10);
		StringBuilder sb = new StringBuilder();
		for (int n : d) {
			sb.append(n);
		}
		return sb.toString();
	}

	public static String emailUnico() {
		return "usuario-" + UUID.randomUUID() + "@teste.com";
	}

	public static String cadastroJson(String nome, String cpf, String email, String senha) {
		return """
				{ "nome": "%s", "cpf": "%s", "email": "%s", "senha": "%s" }
				""".formatted(nome, cpf, email, senha);
	}

	public static String loginJson(String email, String senha) {
		return """
				{ "email": "%s", "senha": "%s" }
				""".formatted(email, senha);
	}

	private static boolean todosIguais(int[] d) {
		for (int i = 1; i < 9; i++) {
			if (d[i] != d[0]) {
				return false;
			}
		}
		return true;
	}

	private static int digito(int[] d, int quantidade) {
		int soma = 0;
		for (int i = 0; i < quantidade; i++) {
			soma += d[i] * (quantidade + 1 - i);
		}
		int resto = soma % 11;
		return resto < 2 ? 0 : 11 - resto;
	}

}
