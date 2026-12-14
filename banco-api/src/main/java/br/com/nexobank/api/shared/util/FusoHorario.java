package br.com.nexobank.api.shared.util;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;

public final class FusoHorario {

	/** Fuso das regras de horário e das datas do extrato (seção 4). */
	public static final ZoneId SAO_PAULO = ZoneId.of("America/Sao_Paulo");

	private FusoHorario() {
	}

	/** Respostas sempre em ISO-8601 UTC, independentemente do fuso da JVM. */
	public static OffsetDateTime emUtc(OffsetDateTime dataHora) {
		return dataHora == null ? null : dataHora.withOffsetSameInstant(ZoneOffset.UTC);
	}

}
