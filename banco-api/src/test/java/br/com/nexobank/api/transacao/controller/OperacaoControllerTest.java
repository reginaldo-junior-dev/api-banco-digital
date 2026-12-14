package br.com.nexobank.api.transacao.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import br.com.nexobank.api.IntegrationTest;
import br.com.nexobank.api.conta.model.Conta;
import br.com.nexobank.api.conta.model.StatusConta;
import br.com.nexobank.api.conta.repository.ContaRepository;
import br.com.nexobank.api.transacao.model.Lancamento;
import br.com.nexobank.api.transacao.model.TipoLancamento;
import br.com.nexobank.api.transacao.model.TipoMovimento;
import br.com.nexobank.api.transacao.repository.LancamentoRepository;

class OperacaoControllerTest extends IntegrationTest {

	@Autowired
	private ContaRepository contaRepository;

	@Autowired
	private LancamentoRepository lancamentoRepository;

	@Test
	void depositoComSucessoAtualizaSaldoEGeraLancamentoCredito() throws Exception {
		Cliente cliente = novoCliente("Otto Vieira Lima");

		mockMvc.perform(post("/api/v1/depositos").header(HttpHeaders.AUTHORIZATION, cliente.bearer())
						.header("Idempotency-Key", UUID.randomUUID().toString())
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"valor\": 150.00, \"descricao\": \"Salário\" }"))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.id").isNotEmpty())
				.andExpect(jsonPath("$.natureza").value("DEPOSITO"))
				.andExpect(jsonPath("$.valor").value(150.00))
				.andExpect(jsonPath("$.descricao").value("Salário"))
				.andExpect(jsonPath("$.origem").value(nullValue()))
				.andExpect(jsonPath("$.destino.titular").value("Otto V. L."))
				.andExpect(jsonPath("$.destino.agencia").value("0001"))
				.andExpect(jsonPath("$.destino.conta").value("****" + cliente.numeroConta().substring(4)))
				.andExpect(jsonPath("$.saldoAtual").value(150.00))
				.andExpect(jsonPath("$.criadaEm").isNotEmpty());

		Conta conta = conta(cliente);
		assertThat(conta.getSaldo()).isEqualByComparingTo("150.00");
		List<Lancamento> lancamentos = lancamentoRepository.findByContaId(conta.getId());
		assertThat(lancamentos).singleElement().satisfies(l -> {
			assertThat(l.getTipo()).isEqualTo(TipoLancamento.CREDITO);
			assertThat(l.getTipoMovimento()).isEqualTo(TipoMovimento.DEPOSITO);
			assertThat(l.getValor()).isEqualByComparingTo("150.00");
			assertThat(l.getSaldoApos()).isEqualByComparingTo("150.00");
			assertThat(l.getCategoria()).isNull();
		});
	}

	@Test
	void saqueComSucessoAtualizaSaldoEGeraLancamentoDebito() throws Exception {
		Cliente cliente = novoCliente("Paula Freitas");
		depositar(cliente, "500.00").andExpect(status().isCreated());

		sacar(cliente, "120.50")
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.natureza").value("SAQUE"))
				.andExpect(jsonPath("$.origem.titular").value("Paula F."))
				.andExpect(jsonPath("$.destino").value(nullValue()))
				.andExpect(jsonPath("$.saldoAtual").value(379.50));

		Conta conta = conta(cliente);
		assertThat(conta.getSaldo()).isEqualByComparingTo("379.50");
		assertThat(lancamentoRepository.findByContaId(conta.getId()))
				.filteredOn(l -> l.getTipoMovimento() == TipoMovimento.SAQUE)
				.singleElement()
				.satisfies(l -> {
					assertThat(l.getTipo()).isEqualTo(TipoLancamento.DEBITO);
					assertThat(l.getValor()).isEqualByComparingTo("120.50");
					assertThat(l.getSaldoApos()).isEqualByComparingTo("379.50");
				});
	}

	@Test
	void saqueSemSaldoRetorna422ENaoAlteraNada() throws Exception {
		Cliente cliente = novoCliente("Quim Santos");
		depositar(cliente, "50.00").andExpect(status().isCreated());

		sacar(cliente, "50.01")
				.andExpect(status().is(422))
				.andExpect(jsonPath("$.codigo").value("SALDO_INSUFICIENTE"));

		Conta conta = conta(cliente);
		assertThat(conta.getSaldo()).isEqualByComparingTo("50.00");
		assertThat(lancamentoRepository.findByContaId(conta.getId())).hasSize(1);
	}

	@Test
	void depositoNoLimiteEhAceitoEUmCentavoAcimaRetorna422() throws Exception {
		Cliente cliente = novoCliente("Rita Campos");

		depositar(cliente, "50000.00").andExpect(status().isCreated());
		depositar(cliente, "50000.01")
				.andExpect(status().is(422))
				.andExpect(jsonPath("$.codigo").value("LIMITE_POR_OPERACAO_EXCEDIDO"));
	}

	@Test
	void saqueNoLimiteEhAceitoEUmCentavoAcimaRetorna422() throws Exception {
		Cliente cliente = novoCliente("Saulo Pinto");
		depositar(cliente, "5000.00").andExpect(status().isCreated());

		sacar(cliente, "2000.00").andExpect(status().isCreated());
		sacar(cliente, "2000.01")
				.andExpect(status().is(422))
				.andExpect(jsonPath("$.codigo").value("LIMITE_POR_OPERACAO_EXCEDIDO"));
	}

	@Test
	void contaBloqueadaNaoDepositaNemSaca() throws Exception {
		Cliente cliente = novoCliente("Tais Moreira");
		depositar(cliente, "100.00").andExpect(status().isCreated());
		bloquear(cliente);

		depositar(cliente, "10.00")
				.andExpect(status().is(422))
				.andExpect(jsonPath("$.codigo").value("CONTA_BLOQUEADA"));
		sacar(cliente, "10.00")
				.andExpect(status().is(422))
				.andExpect(jsonPath("$.codigo").value("CONTA_BLOQUEADA"));
		assertThat(conta(cliente).getSaldo()).isEqualByComparingTo("100.00");
	}

	@Test
	void valorComMaisDeDuasCasasRetorna400() throws Exception {
		Cliente cliente = novoCliente("Ugo Barros");

		depositar(cliente, "10.001")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.codigo").value("DADOS_INVALIDOS"))
				.andExpect(jsonPath("$.campos[*].campo", hasItem("valor")));
	}

	@Test
	void valorSemCasasDecimaisVoltaComDuasCasas() throws Exception {
		Cliente cliente = novoCliente("Wilma Casas");

		String resposta = depositar(cliente, "150").andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString();

		assertThat(resposta).contains("\"valor\":150.00").contains("\"saldoAtual\":150.00");
	}

	@Test
	void valorZeroOuNegativoRetorna400() throws Exception {
		Cliente cliente = novoCliente("Vera Lopes");

		depositar(cliente, "0").andExpect(status().isBadRequest());
		sacar(cliente, "-5.00").andExpect(status().isBadRequest());
	}

	private ResultActions sacar(Cliente cliente, String valor) throws Exception {
		return mockMvc.perform(post("/api/v1/saques").header(HttpHeaders.AUTHORIZATION, cliente.bearer())
				.header("Idempotency-Key", UUID.randomUUID().toString())
				.contentType(MediaType.APPLICATION_JSON)
				.content("{ \"valor\": " + valor + " }"));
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
