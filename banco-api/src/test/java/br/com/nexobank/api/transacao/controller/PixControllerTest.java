package br.com.nexobank.api.transacao.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

import br.com.nexobank.api.IntegrationTest;
import br.com.nexobank.api.conta.model.Conta;
import br.com.nexobank.api.conta.model.StatusConta;
import br.com.nexobank.api.conta.repository.ContaRepository;
import br.com.nexobank.api.transacao.model.TipoLancamento;
import br.com.nexobank.api.transacao.model.TipoMovimento;
import br.com.nexobank.api.transacao.repository.LancamentoRepository;

class PixControllerTest extends IntegrationTest {

	private static final LocalDate DIA = LocalDate.of(2026, 12, 14);

	@Autowired
	private ContaRepository contaRepository;

	@Autowired
	private LancamentoRepository lancamentoRepository;

	@BeforeEach
	void fixarHorarioComercial() {
		// Fixa o relógio às 14:00 de São Paulo, para o limite noturno não interferir quando a CI roda à noite.
		relogio.fixar(DIA.atTime(14, 0));
	}

	@AfterEach
	void restaurarRelogio() {
		relogio.restaurar();
	}

	@Test
	void pixComSucessoGeraDoisLancamentosESaldosCorretos() throws Exception {
		Cliente origem = novoCliente("Reginaldo Junior Wagner Silva");
		Cliente destino = novoCliente("Fulano Beltrano");
		depositar(origem, "1000.00").andExpect(status().isCreated());
		String chave = criarChaveEmail(destino);
		// Com o relógio fixo, depósito e Pix teriam o mesmo horário; avança para o extrato ter ordem definida.
		relogio.avancar(Duration.ofMinutes(1));

		mockMvc.perform(post("/api/v1/transferencias/pix").header(HttpHeaders.AUTHORIZATION, origem.bearer())
						.header("Idempotency-Key", UUID.randomUUID().toString())
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"chaveDestino\": \"" + chave + "\", \"valor\": 50.00, \"descricao\": \"Almoço\" }"))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.natureza").value("PIX"))
				.andExpect(jsonPath("$.valor").value(50.00))
				.andExpect(jsonPath("$.descricao").value("Almoço"))
				.andExpect(jsonPath("$.origem.titular").value("Reginaldo J. W. S."))
				.andExpect(jsonPath("$.origem.conta").value("****" + origem.numeroConta().substring(4)))
				.andExpect(jsonPath("$.destino.titular").value("Fulano B."))
				.andExpect(jsonPath("$.destino.agencia").value("0001"))
				.andExpect(jsonPath("$.destino.conta").value("****" + destino.numeroConta().substring(4)))
				.andExpect(jsonPath("$.saldoAtual").value(950.00))
				.andExpect(jsonPath("$.criadaEm").value("2026-12-14T17:01:00Z"));

		Conta contaOrigem = conta(origem);
		Conta contaDestino = conta(destino);
		assertThat(contaOrigem.getSaldo()).isEqualByComparingTo("950.00");
		assertThat(contaDestino.getSaldo()).isEqualByComparingTo("50.00");
		assertThat(lancamentoRepository.findByContaId(contaOrigem.getId()))
				.filteredOn(l -> l.getTipoMovimento() == TipoMovimento.PIX_ENVIADO)
				.singleElement()
				.satisfies(l -> {
					assertThat(l.getTipo()).isEqualTo(TipoLancamento.DEBITO);
					assertThat(l.getValor()).isEqualByComparingTo("50.00");
					assertThat(l.getSaldoApos()).isEqualByComparingTo("950.00");
				});
		assertThat(lancamentoRepository.findByContaId(contaDestino.getId()))
				.singleElement()
				.satisfies(l -> {
					assertThat(l.getTipo()).isEqualTo(TipoLancamento.CREDITO);
					assertThat(l.getTipoMovimento()).isEqualTo(TipoMovimento.PIX_RECEBIDO);
					assertThat(l.getValor()).isEqualByComparingTo("50.00");
					assertThat(l.getSaldoApos()).isEqualByComparingTo("50.00");
				});

		mockMvc.perform(get("/api/v1/contas/me/extrato").header(HttpHeaders.AUTHORIZATION, origem.bearer()))
				.andExpect(jsonPath("$.conteudo[0].tipoMovimento").value("PIX_ENVIADO"))
				.andExpect(jsonPath("$.conteudo[0].descricao").value("Almoço"))
				.andExpect(jsonPath("$.conteudo[0].contraparte").value("Fulano B."));
		mockMvc.perform(get("/api/v1/contas/me/extrato").header(HttpHeaders.AUTHORIZATION, destino.bearer()))
				.andExpect(jsonPath("$.conteudo[0].tipoMovimento").value("PIX_RECEBIDO"))
				.andExpect(jsonPath("$.conteudo[0].contraparte").value("Reginaldo J. W. S."));
	}

	// ---- Erros na ordem da seção 6.4: cada cenário também viola a regra seguinte, provando a precedência ----

	@Test
	void regra1ChaveInexistenteVemAntesDoLimitePorOperacao() throws Exception {
		Cliente origem = novoCliente("Ana Ordem");

		pix(origem, "ninguem-" + UUID.randomUUID() + "@x.com", "6000.00")
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.codigo").value("CHAVE_PIX_NAO_ENCONTRADA"));
	}

	@Test
	void regra2PropriaContaVemAntesDoLimitePorOperacao() throws Exception {
		Cliente origem = novoCliente("Beto Ordem");
		String chave = criarChaveEmail(origem);

		pix(origem, chave, "6000.00")
				.andExpect(status().is(422))
				.andExpect(jsonPath("$.codigo").value("TRANSFERENCIA_PARA_PROPRIA_CONTA"));
	}

	@Test
	void regra3LimitePorOperacaoVemAntesDaContaBloqueada() throws Exception {
		Cliente origem = novoCliente("Cris Ordem");
		String chave = criarChaveEmail(novoCliente("Destino Ordem"));
		depositar(origem, "10000.00");
		bloquear(origem);

		pix(origem, chave, "5000.01")
				.andExpect(status().is(422))
				.andExpect(jsonPath("$.codigo").value("LIMITE_POR_OPERACAO_EXCEDIDO"));
	}

	@Test
	void regra4LimiteNoturnoVemAntesDaContaBloqueada() throws Exception {
		relogio.fixar(DIA.atTime(21, 0));
		Cliente origem = novoCliente("Davi Ordem");
		String chave = criarChaveEmail(novoCliente("Destino Ordem"));
		depositar(origem, "5000.00");
		bloquear(origem);

		pix(origem, chave, "1500.00")
				.andExpect(status().is(422))
				.andExpect(jsonPath("$.codigo").value("LIMITE_NOTURNO_EXCEDIDO"));
	}

	@Test
	void regra6OrigemBloqueadaVemAntesDoDestinoIndisponivel() throws Exception {
		Cliente origem = novoCliente("Elis Ordem");
		Cliente destino = novoCliente("Destino Ordem");
		String chave = criarChaveEmail(destino);
		depositar(origem, "100.00");
		bloquear(origem);
		bloquear(destino);

		pix(origem, chave, "10.00")
				.andExpect(status().is(422))
				.andExpect(jsonPath("$.codigo").value("CONTA_BLOQUEADA"));
	}

	@Test
	void regra7DestinoIndisponivelVemAntesDoSaldo() throws Exception {
		Cliente origem = novoCliente("Fabi Ordem");
		Cliente destino = novoCliente("Destino Ordem");
		String chave = criarChaveEmail(destino);
		bloquear(destino);

		pix(origem, chave, "10.00")
				.andExpect(status().is(422))
				.andExpect(jsonPath("$.codigo").value("CONTA_DESTINO_INDISPONIVEL"));
	}

	@Test
	void regra8LimiteDiarioVemAntesDoSaldo() throws Exception {
		Cliente origem = novoCliente("Gui Ordem");
		String chave = criarChaveEmail(novoCliente("Destino Ordem"));
		depositar(origem, "10000.00");
		pix(origem, chave, "5000.00").andExpect(status().isCreated());
		pix(origem, chave, "5000.00").andExpect(status().isCreated());

		// Saldo zerado e limite diário atingido: o erro deve ser o do limite.
		pix(origem, chave, "0.01")
				.andExpect(status().is(422))
				.andExpect(jsonPath("$.codigo").value("LIMITE_DIARIO_EXCEDIDO"));
	}

	@Test
	void regra9SaldoInsuficiente() throws Exception {
		Cliente origem = novoCliente("Hana Ordem");
		String chave = criarChaveEmail(novoCliente("Destino Ordem"));
		depositar(origem, "30.00");

		pix(origem, chave, "30.01")
				.andExpect(status().is(422))
				.andExpect(jsonPath("$.codigo").value("SALDO_INSUFICIENTE"));
		assertThat(conta(origem).getSaldo()).isEqualByComparingTo("30.00");
	}

	// ---- Limites ----

	@Test
	void limitePorOperacaoAceitaExatamente5000() throws Exception {
		Cliente origem = novoCliente("Iara Limite");
		String chave = criarChaveEmail(novoCliente("Destino Limite"));
		depositar(origem, "6000.00");

		pix(origem, chave, "5000.00").andExpect(status().isCreated());
	}

	@Test
	void limiteNoturnoAs21h() throws Exception {
		relogio.fixar(DIA.atTime(21, 0));
		Cliente origem = novoCliente("Juca Noite");
		String chave = criarChaveEmail(novoCliente("Destino Noite"));
		depositar(origem, "5000.00");

		pix(origem, chave, "1000.00").andExpect(status().isCreated());
		pix(origem, chave, "1000.01")
				.andExpect(status().is(422))
				.andExpect(jsonPath("$.codigo").value("LIMITE_NOTURNO_EXCEDIDO"));
	}

	@Test
	void limiteNoturnoNaoValeAs6h() throws Exception {
		relogio.fixar(DIA.atTime(6, 0));
		Cliente origem = novoCliente("Kika Manha");
		String chave = criarChaveEmail(novoCliente("Destino Manha"));
		depositar(origem, "5000.00");

		pix(origem, chave, "1500.00").andExpect(status().isCreated());
	}

	@Test
	void limiteNoturnoValeAs5h59() throws Exception {
		relogio.fixar(LocalDateTime.of(DIA, LocalTime.of(5, 59, 59)));
		Cliente origem = novoCliente("Lia Madrugada");
		String chave = criarChaveEmail(novoCliente("Destino Madrugada"));
		depositar(origem, "5000.00");

		pix(origem, chave, "1500.00")
				.andExpect(status().is(422))
				.andExpect(jsonPath("$.codigo").value("LIMITE_NOTURNO_EXCEDIDO"));
	}

	@Test
	void limiteDiarioSomaVariosPixEZeraNoDiaSeguinte() throws Exception {
		Cliente origem = novoCliente("Mel Diario");
		String chave = criarChaveEmail(novoCliente("Destino Diario"));
		depositar(origem, "20000.00");
		depositar(origem, "20000.00");

		pix(origem, chave, "4000.00").andExpect(status().isCreated());
		pix(origem, chave, "3000.00").andExpect(status().isCreated());
		pix(origem, chave, "2500.00").andExpect(status().isCreated());
		pix(origem, chave, "500.00").andExpect(status().isCreated());
		pix(origem, chave, "0.01")
				.andExpect(status().is(422))
				.andExpect(jsonPath("$.codigo").value("LIMITE_DIARIO_EXCEDIDO"));

		// No dia seguinte (São Paulo), a soma recomeça.
		relogio.avancar(Duration.ofDays(1));
		Cliente amanha = renovarToken(origem);
		pix(amanha, chave, "5000.00").andExpect(status().isCreated());
	}

	@Test
	void valorComMaisDeDuasCasasRetorna400() throws Exception {
		Cliente origem = novoCliente("Nina Casas");
		String chave = criarChaveEmail(novoCliente("Destino Casas"));

		pix(origem, chave, "10.001")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.codigo").value("DADOS_INVALIDOS"));
	}

	@Test
	void semIdempotencyKeyRetorna400() throws Exception {
		Cliente origem = novoCliente("Otto Chave");
		String chave = criarChaveEmail(novoCliente("Destino Chave"));

		mockMvc.perform(post("/api/v1/transferencias/pix").header(HttpHeaders.AUTHORIZATION, origem.bearer())
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"chaveDestino\": \"" + chave + "\", \"valor\": 10.00 }"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.codigo").value("IDEMPOTENCY_KEY_INVALIDA"));
	}

	private Conta conta(Cliente cliente) {
		return contaRepository.findByUsuarioId(cliente.usuarioId()).orElseThrow();
	}

	private void bloquear(Cliente cliente) {
		Conta conta = conta(cliente);
		conta.setStatus(StatusConta.BLOQUEADA);
		conta.setMotivoBloqueio("Teste");
		contaRepository.save(conta);
	}

}
