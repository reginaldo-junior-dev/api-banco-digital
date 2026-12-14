package br.com.nexobank.api.shared.util;

import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Supplier;

/** Executa uma chamada externa (IA) com tempo máximo. Estourado o tempo, lança {@link TimeoutException}. */
public final class ChamadaComTimeout {

	private static final ExecutorService EXECUTOR = Executors.newVirtualThreadPerTaskExecutor();

	private ChamadaComTimeout() {
	}

	public static <T> T executar(Supplier<T> chamada, Duration limite) throws TimeoutException, ExecutionException {
		CompletableFuture<T> futuro = CompletableFuture.supplyAsync(chamada, EXECUTOR);
		try {
			return futuro.get(limite.toMillis(), TimeUnit.MILLISECONDS);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			throw new ExecutionException(e);
		} finally {
			futuro.cancel(true);
		}
	}

}
