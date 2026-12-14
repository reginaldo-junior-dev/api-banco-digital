package br.com.nexobank.api.shared.idempotencia;

import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Apaga, a cada hora, as chaves de idempotência com mais de 24h (seção 7.2). */
@Component
public class LimpezaChavesIdempotencia {

	static final Duration VALIDADE = Duration.ofHours(24);
	private static final Logger log = LoggerFactory.getLogger(LimpezaChavesIdempotencia.class);

	private final ChaveIdempotenciaRepository repository;
	private final Clock clock;

	public LimpezaChavesIdempotencia(ChaveIdempotenciaRepository repository, Clock clock) {
		this.repository = repository;
		this.clock = clock;
	}

	@Scheduled(cron = "0 0 * * * *")
	@Transactional
	public void limpar() {
		long apagadas = repository.deleteByCriadaEmBefore(OffsetDateTime.now(clock).minus(VALIDADE));
		if (apagadas > 0) {
			log.info("{} chaves de idempotência expiradas foram apagadas", apagadas);
		}
	}

}
