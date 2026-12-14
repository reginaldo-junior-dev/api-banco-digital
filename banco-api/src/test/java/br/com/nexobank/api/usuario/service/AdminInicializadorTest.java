package br.com.nexobank.api.usuario.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;

import br.com.nexobank.api.IntegrationTest;
import br.com.nexobank.api.usuario.model.Perfil;
import br.com.nexobank.api.usuario.model.Usuario;
import br.com.nexobank.api.usuario.repository.UsuarioRepository;

class AdminInicializadorTest extends IntegrationTest {

	@Autowired
	private AdminInicializador adminInicializador;

	@Autowired
	private UsuarioRepository usuarioRepository;

	@Test
	void criaAdminSemContaUmaUnicaVez() {
		Usuario admin = usuarioRepository.findByEmail(ADMIN_EMAIL).orElseThrow();
		assertThat(admin.getPerfil()).isEqualTo(Perfil.ADMIN);
		assertThat(admin.getNome()).isEqualTo("Administrador");
		assertThat(admin.getCpf()).isNull();

		long antes = usuarioRepository.count();
		adminInicializador.run(new DefaultApplicationArguments());

		assertThat(usuarioRepository.count()).isEqualTo(antes);
		assertThat(usuarioRepository.findByEmail(ADMIN_EMAIL).orElseThrow().getId()).isEqualTo(admin.getId());
	}

}
