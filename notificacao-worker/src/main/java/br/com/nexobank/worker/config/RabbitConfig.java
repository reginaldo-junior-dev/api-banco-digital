package br.com.nexobank.worker.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Topologia da seção 8.1, declarada de novo pelo worker (declarar é idempotente; assim o worker sobe
 * mesmo que a banco-api ainda não tenha subido). Cada fila manda as mensagens rejeitadas para o DLX, com a
 * routing key igual ao nome da fila; a DLQ correspondente está ligada ao DLX por essa routing key.
 */
@Configuration
public class RabbitConfig {

	public static final String EXCHANGE_EVENTOS = "banco.eventos";
	public static final String EXCHANGE_DLX = "banco.eventos.dlx";
	public static final String ROUTING_TRANSACAO_CONCLUIDA = "transacao.concluida";
	public static final String FILA_NOTIFICACAO = "notificacao.transacao-concluida";
	public static final String FILA_CATEGORIZACAO = "categorizacao.transacao-concluida";

	@Bean
	TopicExchange exchangeEventos() {
		return new TopicExchange(EXCHANGE_EVENTOS, true, false);
	}

	@Bean
	DirectExchange exchangeDlx() {
		return new DirectExchange(EXCHANGE_DLX, true, false);
	}

	@Bean
	Queue filaNotificacao() {
		return filaComDlq(FILA_NOTIFICACAO);
	}

	@Bean
	Queue filaNotificacaoDlq() {
		return QueueBuilder.durable(FILA_NOTIFICACAO + ".dlq").build();
	}

	@Bean
	Queue filaCategorizacao() {
		return filaComDlq(FILA_CATEGORIZACAO);
	}

	@Bean
	Queue filaCategorizacaoDlq() {
		return QueueBuilder.durable(FILA_CATEGORIZACAO + ".dlq").build();
	}

	@Bean
	Binding bindingNotificacao() {
		return BindingBuilder.bind(filaNotificacao()).to(exchangeEventos()).with(ROUTING_TRANSACAO_CONCLUIDA);
	}

	@Bean
	Binding bindingCategorizacao() {
		return BindingBuilder.bind(filaCategorizacao()).to(exchangeEventos()).with(ROUTING_TRANSACAO_CONCLUIDA);
	}

	@Bean
	Binding bindingNotificacaoDlq() {
		return BindingBuilder.bind(filaNotificacaoDlq()).to(exchangeDlx()).with(FILA_NOTIFICACAO);
	}

	@Bean
	Binding bindingCategorizacaoDlq() {
		return BindingBuilder.bind(filaCategorizacaoDlq()).to(exchangeDlx()).with(FILA_CATEGORIZACAO);
	}

	/**
	 * Converte pelo tipo do parâmetro do listener (o worker tem a sua própria cópia do record do evento, então
	 * não pode depender do nome de classe enviado pela banco-api).
	 */
	@Bean
	MessageConverter messageConverter() {
		JacksonJsonMessageConverter conversor = new JacksonJsonMessageConverter();
		conversor.setAlwaysConvertToInferredType(true);
		return conversor;
	}

	private static Queue filaComDlq(String nome) {
		return QueueBuilder.durable(nome)
				.deadLetterExchange(EXCHANGE_DLX)
				.deadLetterRoutingKey(nome)
				.build();
	}

}
