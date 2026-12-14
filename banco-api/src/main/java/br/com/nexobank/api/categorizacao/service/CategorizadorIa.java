package br.com.nexobank.api.categorizacao.service;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.time.Duration;
import java.util.Locale;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;

import br.com.nexobank.api.shared.util.ChamadaComTimeout;
import br.com.nexobank.api.shared.util.Moeda;
import br.com.nexobank.api.transacao.model.Categoria;
import br.com.nexobank.api.transacao.model.CategoriaOrigem;

/**
 * Categorização com IA (Spring AI ChatClient + Anthropic). Envia só a descrição e o valor e pede uma única palavra
 * entre as 10 categorias. Resposta fora das categorias → OUTROS (origem IA). Erro ou mais de 10s →
 * {@link CategorizadorPorRegra} (origem REGRA).
 */
public class CategorizadorIa implements CategorizadorTransacao {

	static final Duration TIMEOUT_PADRAO = Duration.ofSeconds(10);
	private static final Logger log = LoggerFactory.getLogger(CategorizadorIa.class);
	private static final Resource PROMPT = new ClassPathResource("prompts/categorizar.st");

	private final ChatClient chatClient;
	private final CategorizadorPorRegra porRegra;
	private final Duration timeout;

	public CategorizadorIa(ChatClient chatClient, CategorizadorPorRegra porRegra) {
		this(chatClient, porRegra, TIMEOUT_PADRAO);
	}

	CategorizadorIa(ChatClient chatClient, CategorizadorPorRegra porRegra, Duration timeout) {
		this.chatClient = chatClient;
		this.porRegra = porRegra;
		this.timeout = timeout;
	}

	@Override
	public Resultado categorizar(String descricao, BigDecimal valor) {
		String resposta;
		try {
			resposta = ChamadaComTimeout.executar(() -> chatClient.prompt()
					.user(u -> u.text(PROMPT)
							.param("descricao", descricao)
							.param("valor", Moeda.formatar(valor).substring(3)))
					.call()
					.content(), timeout);
		} catch (Exception e) {
			log.warn("Falha na categorização por IA; usando a categorização por regra: {}", e.toString());
			return porRegra.categorizar(descricao, valor);
		}
		return new Resultado(interpretar(resposta), CategoriaOrigem.IA);
	}

	/** "Alimentação." → ALIMENTACAO. Qualquer coisa fora das 10 categorias atribuíveis vira OUTROS. */
	static Categoria interpretar(String resposta) {
		if (resposta == null) {
			return Categoria.OUTROS;
		}
		String normalizada = Normalizer.normalize(resposta, Normalizer.Form.NFD)
				.replaceAll("\\p{M}", "")
				.toUpperCase(Locale.ROOT)
				.trim()
				.replaceAll("[^A-Z_ ]", "")
				.trim()
				.replaceAll("\\s+", "_");
		for (Categoria categoria : Categoria.atribuiveis()) {
			if (categoria.name().equals(normalizada)) {
				return categoria;
			}
		}
		return Categoria.OUTROS;
	}

}
