package br.com.nexobank.api.usuario.service;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import br.com.nexobank.api.config.AdminProperties;

@Component
public class AdminInicializador implements ApplicationRunner {

	private final UsuarioService usuarioService;
	private final AdminProperties adminProperties;

	public AdminInicializador(UsuarioService usuarioService, AdminProperties adminProperties) {
		this.usuarioService = usuarioService;
		this.adminProperties = adminProperties;
	}

	@Override
	public void run(ApplicationArguments args) {
		usuarioService.criarAdminSeNaoExistir(adminProperties.email(), adminProperties.senha());
	}

}
