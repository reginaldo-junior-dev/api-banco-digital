package br.com.nexobank.worker.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Properties;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.YamlPropertiesFactoryBean;
import org.springframework.core.io.ClassPathResource;

/**
 * Valores fixos do perfil prod (seção 16.2). Só lê o YAML: o perfil depende de Neon e CloudAMQP, então o contexto
 * não sobe aqui.
 */
class ProdProfileTest {

	@Test
	void perfilProdTemOsValoresFixosDaDemonstracao() {
		YamlPropertiesFactoryBean yaml = new YamlPropertiesFactoryBean();
		yaml.setResources(new ClassPathResource("application-prod.yml"));
		Properties prod = yaml.getObject();

		assertThat(prod.getProperty("nexo.notificacao.envio-email")).isEqualTo("false");
		assertThat(prod.getProperty("management.health.mail.enabled")).isEqualTo("false");
		assertThat(prod.getProperty("spring.datasource.url")).isEqualTo("${DATABASE_URL}");
		assertThat(prod.getProperty("spring.rabbitmq.addresses")).isEqualTo("${RABBITMQ_URL}");
		assertThat(prod.getProperty("server.port")).isEqualTo("${PORT:8081}");
		assertThat(prod.getProperty("server.forward-headers-strategy")).isEqualTo("framework");
		assertThat(prod.getProperty("spring.datasource.hikari.maximum-pool-size")).isEqualTo("5");
	}

}
