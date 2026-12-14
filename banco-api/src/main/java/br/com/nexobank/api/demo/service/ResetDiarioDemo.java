package br.com.nexobank.api.demo.service;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import br.com.nexobank.api.config.NexoDemoProperties;

/** Todo dia às 04:00 (São Paulo), só com o demo habilitado, devolve os saldos da demonstração aos valores iniciais. */
@Component
public class ResetDiarioDemo {

	private final DemoService demoService;
	private final NexoDemoProperties demo;

	public ResetDiarioDemo(DemoService demoService, NexoDemoProperties demo) {
		this.demoService = demoService;
		this.demo = demo;
	}

	@Scheduled(cron = "0 0 4 * * *", zone = "America/Sao_Paulo")
	public void executar() {
		if (demo.habilitado()) {
			demoService.resetarSaldos();
		}
	}

}
