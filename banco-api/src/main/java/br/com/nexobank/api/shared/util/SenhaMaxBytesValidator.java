package br.com.nexobank.api.shared.util;

import java.nio.charset.StandardCharsets;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class SenhaMaxBytesValidator implements ConstraintValidator<SenhaMaxBytes, String> {

	public static final int LIMITE_BYTES = 72;

	@Override
	public boolean isValid(String senha, ConstraintValidatorContext context) {
		return senha == null || dentroDoLimite(senha);
	}

	public static boolean dentroDoLimite(String senha) {
		return senha.getBytes(StandardCharsets.UTF_8).length <= LIMITE_BYTES;
	}

}
