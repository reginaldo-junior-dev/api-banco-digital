package br.com.nexobank.api;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;

import br.com.nexobank.api.shared.util.FusoHorario;

/**
 * Relógio dos testes: delega ao relógio real até alguém fixar um horário. Quem fixa deve restaurar no fim
 * do teste, porque o contexto Spring (e este bean) é compartilhado entre as classes de teste.
 */
public class RelogioDeTeste extends Clock {

	private static final Clock REAL = Clock.tick(Clock.systemUTC(), Duration.ofNanos(1_000));

	private volatile Instant fixo;

	/** Fixa o relógio num horário de São Paulo. */
	public void fixar(LocalDateTime horarioEmSaoPaulo) {
		this.fixo = horarioEmSaoPaulo.atZone(FusoHorario.SAO_PAULO).toInstant();
	}

	public void avancar(Duration duracao) {
		this.fixo = instant().plus(duracao);
	}

	public void restaurar() {
		this.fixo = null;
	}

	@Override
	public Instant instant() {
		Instant atual = fixo;
		return atual != null ? atual : REAL.instant();
	}

	@Override
	public ZoneId getZone() {
		return ZoneOffset.UTC;
	}

	@Override
	public Clock withZone(ZoneId zona) {
		// Mantém o vínculo com este relógio (fixo ou real) também quando o código pede outro fuso.
		RelogioDeTeste origem = this;
		return new Clock() {
			@Override
			public ZoneId getZone() {
				return zona;
			}

			@Override
			public Clock withZone(ZoneId outraZona) {
				return origem.withZone(outraZona);
			}

			@Override
			public Instant instant() {
				return origem.instant();
			}
		};
	}

}
