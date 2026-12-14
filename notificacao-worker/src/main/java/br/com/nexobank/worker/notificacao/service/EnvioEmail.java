package br.com.nexobank.worker.notificacao.service;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

import br.com.nexobank.worker.notificacao.dto.TransacaoConcluidaEvento;
import br.com.nexobank.worker.notificacao.dto.TransacaoConcluidaEvento.LancamentoEvento;

/**
 * Monta e envia o e-mail em texto puro de cada lançamento (seção 8.5).
 * Com {@code nexo.notificacao.envio-email=false}, não usa o Spring Mail: só registra no log.
 */
@Component
public class EnvioEmail {

	static final String REMETENTE = "Nexo Bank <nao-responda@nexobank.dev>";
	private static final Logger log = LoggerFactory.getLogger(EnvioEmail.class);
	private static final ZoneId SAO_PAULO = ZoneId.of("America/Sao_Paulo");
	private static final DateTimeFormatter DATA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
	private static final DecimalFormatSymbols SIMBOLOS = DecimalFormatSymbols.getInstance(Locale.of("pt", "BR"));

	private final JavaMailSender mailSender;
	private final boolean envioHabilitado;

	public EnvioEmail(JavaMailSender mailSender, @Value("${nexo.notificacao.envio-email:true}") boolean envioHabilitado) {
		this.mailSender = mailSender;
		this.envioHabilitado = envioHabilitado;
	}

	public Mensagem montar(TransacaoConcluidaEvento evento, LancamentoEvento lancamento) {
		String valor = moeda(evento.valor());
		String assunto = switch (lancamento.tipoMovimento()) {
			case DEPOSITO -> "Depósito de " + valor + " recebido";
			case SAQUE -> "Saque de " + valor + " realizado";
			case PIX_ENVIADO -> "Pix de " + valor + " enviado";
			case PIX_RECEBIDO -> "Você recebeu um Pix de " + valor;
		};
		StringBuilder corpo = new StringBuilder()
				.append("Olá, ").append(lancamento.titularNome()).append(".\n\n")
				.append(assunto).append(".\n\n")
				.append("Valor: ").append(valor).append('\n')
				.append("Data/hora: ").append(dataHora(evento.ocorridoEm())).append(" (horário de Brasília)\n");
		if (evento.descricao() != null && !evento.descricao().isBlank()) {
			corpo.append("Descrição: ").append(evento.descricao()).append('\n');
		}
		corpo.append("Saldo após a operação: ").append(moeda(lancamento.saldoApos())).append("\n\n")
				.append("Nexo Bank");
		return new Mensagem(lancamento.titularEmail(), assunto, corpo.toString());
	}

	public void enviar(Mensagem mensagem) {
		if (!envioHabilitado) {
			log.info("Notificação registrada (envio de e-mail desativado)");
			return;
		}
		SimpleMailMessage email = new SimpleMailMessage();
		email.setFrom(REMETENTE);
		email.setTo(mensagem.destinatario());
		email.setSubject(mensagem.assunto());
		email.setText(mensagem.corpo());
		mailSender.send(email);
	}

	static String moeda(BigDecimal valor) {
		return "R$ " + new DecimalFormat("#,##0.00", SIMBOLOS).format(valor);
	}

	private static String dataHora(OffsetDateTime instante) {
		return instante.atZoneSameInstant(SAO_PAULO).format(DATA_HORA);
	}

	public record Mensagem(String destinatario, String assunto, String corpo) {
	}

}
