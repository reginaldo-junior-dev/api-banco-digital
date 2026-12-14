package br.com.nexobank.api.shared.util;

import java.util.regex.Pattern;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class CpfValidator implements ConstraintValidator<Cpf, String> {

	private static final Pattern FORMATO = Pattern.compile("\\d{11}|\\d{3}\\.\\d{3}\\.\\d{3}-\\d{2}");

	@Override
	public boolean isValid(String valor, ConstraintValidatorContext context) {
		return valor != null && valido(valor);
	}

	public static boolean valido(String valor) {
		if (!FORMATO.matcher(valor).matches()) {
			return false;
		}
		String cpf = normalizar(valor);
		if (cpf.chars().distinct().count() == 1) {
			return false;
		}
		return digitoVerificador(cpf, 9) == cpf.charAt(9) - '0'
				&& digitoVerificador(cpf, 10) == cpf.charAt(10) - '0';
	}

	public static String normalizar(String valor) {
		return valor.replaceAll("\\D", "");
	}

	private static int digitoVerificador(String cpf, int quantidade) {
		int soma = 0;
		for (int i = 0; i < quantidade; i++) {
			soma += (cpf.charAt(i) - '0') * (quantidade + 1 - i);
		}
		int resto = soma % 11;
		return resto < 2 ? 0 : 11 - resto;
	}

}
