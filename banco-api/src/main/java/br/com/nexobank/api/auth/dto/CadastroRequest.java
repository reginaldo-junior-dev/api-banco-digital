package br.com.nexobank.api.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import br.com.nexobank.api.shared.util.Cpf;
import br.com.nexobank.api.shared.util.SenhaMaxBytes;

public record CadastroRequest(
		@NotBlank(message = "O nome é obrigatório")
		@Size(max = 120, message = "O nome deve ter no máximo 120 caracteres")
		String nome,

		@NotNull(message = "O CPF é obrigatório")
		@Cpf
		String cpf,

		@NotBlank(message = "O e-mail é obrigatório")
		@Email(message = "E-mail inválido")
		@Size(max = 160, message = "O e-mail deve ter no máximo 160 caracteres")
		String email,

		@NotBlank(message = "A senha é obrigatória")
		@Pattern(regexp = "^(?=.*\\p{L})(?=.*\\d).{8,}$",
				message = "A senha deve ter no mínimo 8 caracteres, com pelo menos 1 letra e 1 número")
		@SenhaMaxBytes
		String senha) {
}
