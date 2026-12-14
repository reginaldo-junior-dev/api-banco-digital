package br.com.nexobank.api;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.boot.security.autoconfigure.UserDetailsServiceAutoConfiguration;

// A autenticação é só por JWT: sem o usuário em memória (e a senha gerada no log) do Spring Boot.
@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
@ConfigurationPropertiesScan
public class NexoBankApiApplication {

	public static void main(String[] args) {
		SpringApplication.run(NexoBankApiApplication.class, args);
	}

}
