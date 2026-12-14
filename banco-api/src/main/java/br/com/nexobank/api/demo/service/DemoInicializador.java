package br.com.nexobank.api.demo.service;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import br.com.nexobank.api.config.NexoDemoProperties;

/** Com o demo habilitado (perfil prod), cria Ana Demo e Bruno Demo na inicialização, se ainda não existirem. */
@Component
public class DemoInicializador implements ApplicationRunner {

	private final DemoService demoService;
	private final NexoDemoProperties demo;

	public DemoInicializador(DemoService demoService, NexoDemoProperties demo) {
		this.demoService = demoService;
		this.demo = demo;
	}

	@Override
	public void run(ApplicationArguments args) {
		if (demo.habilitado()) {
			demoService.criarUsuariosSeNaoExistirem();
		}
	}

}
