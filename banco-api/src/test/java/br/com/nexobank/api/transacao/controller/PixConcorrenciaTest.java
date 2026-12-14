package br.com.nexobank.api.transacao.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpServletResponse;

import com.jayway.jsonpath.JsonPath;

import br.com.nexobank.api.IntegrationTest;
import br.com.nexobank.api.conta.model.Conta;
import br.com.nexobank.api.conta.repository.ContaRepository;

class PixConcorrenciaTest extends IntegrationTest {

	@Autowired
	private ContaRepository contaRepository;

	@BeforeEach
	void fixarHorarioComercial() {
		relogio.fixar(LocalDate.of(2026, 12, 14).atTime(14, 0));
	}

	@AfterEach
	void restaurarRelogio() {
		relogio.restaurar();
	}

	@Test
	@Timeout(value = 60, unit = TimeUnit.SECONDS)
	void dezPixSimultaneosDe20ComSaldoDe100ResultamEmCincoSucessos() throws Exception {
		Cliente origem = novoCliente("Paulo Concorrente");
		String chave = criarChaveEmail(novoCliente("Destino Concorrente"));
		depositar(origem, "100.00").andExpect(status().isCreated());

		List<MockHttpServletResponse> respostas = emParalelo(10, () -> pix(origem, chave, "20.00"));

		long sucessos = respostas.stream().filter(r -> r.getStatus() == 201).count();
		List<String> erros = new ArrayList<>();
		for (MockHttpServletResponse resposta : respostas) {
			if (resposta.getStatus() != 201) {
				assertThat(resposta.getStatus()).isEqualTo(422);
				erros.add(JsonPath.read(resposta.getContentAsString(), "$.codigo"));
			}
		}
		assertThat(sucessos).isEqualTo(5);
		assertThat(erros).hasSize(5).containsOnly("SALDO_INSUFICIENTE");
		assertThat(conta(origem).getSaldo()).isEqualByComparingTo("0.00");
	}

	@Test
	@Timeout(value = 120, unit = TimeUnit.SECONDS)
	void pixCruzadosEmParaleloNaoTravamEMantemASomaDosSaldos() throws Exception {
		Cliente a = novoCliente("Alfa Cruzado");
		Cliente b = novoCliente("Beta Cruzado");
		String chaveA = criarChaveEmail(a);
		String chaveB = criarChaveEmail(b);
		depositar(a, "100.00").andExpect(status().isCreated());
		depositar(b, "100.00").andExpect(status().isCreated());

		int vezes = 20;
		List<Callable<MockHttpServletResponse>> tarefas = new ArrayList<>();
		for (int i = 0; i < vezes; i++) {
			tarefas.add(() -> pix(a, chaveB, "7.00").andReturn().getResponse());
			tarefas.add(() -> pix(b, chaveA, "5.00").andReturn().getResponse());
		}
		List<MockHttpServletResponse> respostas = executarJuntas(tarefas);

		// Nenhum deadlock nem erro interno: só sucesso ou recusa de negócio.
		for (MockHttpServletResponse resposta : respostas) {
			assertThat(resposta.getStatus()).as(resposta.getContentAsString()).isIn(201, 422);
		}
		assertThat(conta(a).getSaldo().add(conta(b).getSaldo())).isEqualByComparingTo("200.00");
		assertThat(conta(a).getSaldo()).isNotNegative();
		assertThat(conta(b).getSaldo()).isNotNegative();
	}

	private interface Requisicao {
		org.springframework.test.web.servlet.ResultActions executar() throws Exception;
	}

	private List<MockHttpServletResponse> emParalelo(int quantidade, Requisicao requisicao) throws Exception {
		List<Callable<MockHttpServletResponse>> tarefas = new ArrayList<>();
		for (int i = 0; i < quantidade; i++) {
			tarefas.add(() -> requisicao.executar().andReturn().getResponse());
		}
		return executarJuntas(tarefas);
	}

	/** Dispara todas as tarefas ao mesmo tempo (uma thread para cada) e espera os resultados. */
	private static List<MockHttpServletResponse> executarJuntas(List<Callable<MockHttpServletResponse>> tarefas)
			throws Exception {
		CountDownLatch largada = new CountDownLatch(1);
		List<Future<MockHttpServletResponse>> futuros = new ArrayList<>();
		try (ExecutorService executor = Executors.newFixedThreadPool(tarefas.size())) {
			for (Callable<MockHttpServletResponse> tarefa : tarefas) {
				futuros.add(executor.submit(() -> {
					largada.await();
					return tarefa.call();
				}));
			}
			largada.countDown();
		}
		List<MockHttpServletResponse> respostas = new ArrayList<>();
		for (Future<MockHttpServletResponse> futuro : futuros) {
			respostas.add(futuro.get());
		}
		return respostas;
	}

	private Conta conta(Cliente cliente) {
		return contaRepository.findByUsuarioId(cliente.usuarioId()).orElseThrow();
	}

}
