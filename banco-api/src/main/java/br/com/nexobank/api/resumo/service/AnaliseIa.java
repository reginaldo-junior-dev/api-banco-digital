package br.com.nexobank.api.resumo.service;

import java.time.Duration;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;

import br.com.nexobank.api.config.NexoIaProperties;
import br.com.nexobank.api.shared.util.ChamadaComTimeout;

/**
 * Análise em texto do resumo mensal gerada por IA. O ChatClient recebe só os totais (nunca nomes, CPF ou
 * descrições). Devolve vazio com a IA desligada, em caso de erro ou timeout, ou se o texto vier vazio ou com mais
 * de 600 caracteres; nesses casos o resumo usa o texto por template.
 */
@Component
public class AnaliseIa {

	static final int LIMITE_CARACTERES = 600;
	private static final Duration TIMEOUT = Duration.ofSeconds(10);
	private static final Logger log = LoggerFactory.getLogger(AnaliseIa.class);
	private static final Resource PROMPT = new ClassPathResource("prompts/resumo.st");

	private final ChatClient chatClient;
	private final NexoIaProperties ia;

	public AnaliseIa(ChatClient chatClient, NexoIaProperties ia) {
		this.chatClient = chatClient;
		this.ia = ia;
	}

	public Optional<String> gerar(Totais totais) {
		if (!ia.habilitada()) {
			return Optional.empty();
		}
		try {
			String texto = ChamadaComTimeout.executar(() -> chatClient.prompt()
					.user(u -> u.text(PROMPT)
							.param("mes", totais.mes())
							.param("totalEntradas", totais.totalEntradas())
							.param("totalSaidas", totais.totalSaidas())
							.param("saidasPorCategoria", totais.saidasPorCategoria())
							.param("naoCategorizado", totais.naoCategorizado()))
					.call()
					.content(), TIMEOUT);
			if (texto == null || texto.isBlank() || texto.strip().length() > LIMITE_CARACTERES) {
				log.warn("Análise da IA vazia ou acima de {} caracteres; usando o template", LIMITE_CARACTERES);
				return Optional.empty();
			}
			return Optional.of(texto.strip());
		} catch (Exception e) {
			log.warn("Falha na análise por IA; usando o template: {}", e.toString());
			return Optional.empty();
		}
	}

	/** Só números agregados, já formatados para o prompt. */
	public record Totais(String mes, String totalEntradas, String totalSaidas, String saidasPorCategoria,
			String naoCategorizado) {
	}

}
