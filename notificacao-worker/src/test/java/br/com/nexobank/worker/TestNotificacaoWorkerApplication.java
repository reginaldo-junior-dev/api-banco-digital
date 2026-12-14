package br.com.nexobank.worker;

import org.springframework.boot.SpringApplication;

public class TestNotificacaoWorkerApplication {

	public static void main(String[] args) {
		SpringApplication.from(NotificacaoWorkerApplication::main).with(TestcontainersConfiguration.class).run(args);
	}

}
