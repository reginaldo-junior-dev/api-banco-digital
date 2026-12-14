package br.com.nexobank.api.shared.util;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

/**
 * O BCrypt só considera os primeiros 72 bytes da senha (em UTF-8, acentos ocupam 2 bytes).
 */
@Documented
@Constraint(validatedBy = SenhaMaxBytesValidator.class)
@Target({ ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT })
@Retention(RetentionPolicy.RUNTIME)
public @interface SenhaMaxBytes {

	String message() default "A senha deve ter no máximo 72 caracteres";

	Class<?>[] groups() default {};

	Class<? extends Payload>[] payload() default {};

}
