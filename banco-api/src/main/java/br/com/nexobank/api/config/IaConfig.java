package br.com.nexobank.api.config;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

import br.com.nexobank.api.categorizacao.service.CategorizadorIa;
import br.com.nexobank.api.categorizacao.service.CategorizadorPorRegra;
import br.com.nexobank.api.categorizacao.service.CategorizadorTransacao;

@Configuration
public class IaConfig {

	@Bean
	ChatClient chatClient(ChatClient.Builder builder) {
		return builder.build();
	}

	/** Com a IA desligada (padrão), a categorização é só por palavras-chave. */
	@Bean
	@Primary
	CategorizadorTransacao categorizadorTransacao(NexoIaProperties ia, ChatClient chatClient,
			CategorizadorPorRegra porRegra) {
		return ia.habilitada() ? new CategorizadorIa(chatClient, porRegra) : porRegra;
	}

}
