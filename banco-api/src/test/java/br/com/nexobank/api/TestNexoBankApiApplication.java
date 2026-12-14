package br.com.nexobank.api;

import org.springframework.boot.SpringApplication;

public class TestNexoBankApiApplication {

	public static void main(String[] args) {
		SpringApplication.from(NexoBankApiApplication::main).with(TestcontainersConfiguration.class).run(args);
	}

}
