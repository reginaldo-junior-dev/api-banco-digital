package br.com.nexobank.api.categorizacao.service;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.springframework.stereotype.Component;

import br.com.nexobank.api.transacao.model.Categoria;
import br.com.nexobank.api.transacao.model.CategoriaOrigem;

/**
 * Categorização por palavras-chave (sem IA). Compara palavras inteiras, ignorando maiúsculas e acentos.
 * As categorias são testadas na ordem do mapa; a primeira que tiver uma palavra da descrição vence.
 * Sem nenhuma palavra conhecida, o resultado é OUTROS.
 */
@Component
public class CategorizadorPorRegra implements CategorizadorTransacao {

	private static final Map<Categoria, List<String>> PALAVRAS = new LinkedHashMap<>();

	static {
		PALAVRAS.put(Categoria.ALIMENTACAO, List.of("almoco", "jantar", "cafe", "lanche", "restaurante", "ifood",
				"mercado", "supermercado", "padaria", "pizza", "hamburguer"));
		PALAVRAS.put(Categoria.TRANSPORTE, List.of("uber", "99", "gasolina", "combustivel", "onibus", "metro",
				"estacionamento", "taxi", "pedagio"));
		PALAVRAS.put(Categoria.MORADIA, List.of("aluguel", "condominio", "iptu", "reforma", "moveis", "faxina"));
		PALAVRAS.put(Categoria.CONTAS, List.of("luz", "agua", "internet", "telefone", "celular", "energia", "gas",
				"fatura", "boleto"));
		PALAVRAS.put(Categoria.SAUDE, List.of("farmacia", "remedio", "medico", "consulta", "dentista", "hospital",
				"exame"));
		PALAVRAS.put(Categoria.EDUCACAO, List.of("escola", "faculdade", "curso", "livro", "mensalidade",
				"apostila"));
		PALAVRAS.put(Categoria.LAZER, List.of("cinema", "show", "viagem", "bar", "netflix", "spotify", "ingresso",
				"jogo"));
		PALAVRAS.put(Categoria.COMPRAS, List.of("roupa", "sapato", "tenis", "loja", "shopping", "presente",
				"eletronico"));
		PALAVRAS.put(Categoria.TRANSFERENCIA_PESSOAL, List.of("transferencia", "mesada", "emprestimo", "devolucao",
				"reembolso", "divida"));
	}

	@Override
	public Resultado categorizar(String descricao, BigDecimal valor) {
		if (descricao != null) {
			String texto = " " + normalizar(descricao) + " ";
			for (Map.Entry<Categoria, List<String>> entrada : PALAVRAS.entrySet()) {
				for (String palavra : entrada.getValue()) {
					if (texto.contains(" " + palavra + " ")) {
						return new Resultado(entrada.getKey(), CategoriaOrigem.REGRA);
					}
				}
			}
		}
		return new Resultado(Categoria.OUTROS, CategoriaOrigem.REGRA);
	}

	/** Minúsculas, sem acentos e só letras, números e espaços simples ("Almoço, no iFood!" → "almoco no ifood"). */
	static String normalizar(String texto) {
		return Normalizer.normalize(texto, Normalizer.Form.NFD)
				.replaceAll("\\p{M}", "")
				.toLowerCase(Locale.ROOT)
				.replaceAll("[^a-z0-9]+", " ")
				.trim();
	}

	static Map<Categoria, List<String>> palavras() {
		return PALAVRAS;
	}

}
