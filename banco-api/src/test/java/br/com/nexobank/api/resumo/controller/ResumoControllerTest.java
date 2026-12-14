package br.com.nexobank.api.resumo.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.YearMonth;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;

import br.com.nexobank.api.IntegrationTest;
import br.com.nexobank.api.shared.util.FusoHorario;

class ResumoControllerTest extends IntegrationTest {

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@Test
	void calculaTotaisPercentuaisENaoCategorizado() throws Exception {
		Cliente cliente = novoCliente("Nina Resumo");
		String chave = criarChaveEmail(novoCliente("Destino Resumo"));
		depositar(cliente, "3000.00");
		pixComDescricao(cliente, chave, "500.00", "Almoço da semana");
		pixComDescricao(cliente, chave, "250.00", "Uber");
		sacar(cliente, "500.00");
		pixComDescricao(cliente, chave, "100.00", "Presente");
		aguardarTudoCategorizado(cliente);
		// Simula um débito ainda não categorizado.
		jdbcTemplate.update("""
				update lancamento set categoria = null, categoria_origem = null
				where valor = 100.00 and tipo = 'DEBITO'
				  and conta_id = (select id from conta where usuario_id = ?)
				""", cliente.usuarioId());

		resumo(cliente, mesAtual())
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.mes").value(mesAtual()))
				.andExpect(jsonPath("$.totalEntradas").value(3000.00))
				.andExpect(jsonPath("$.totalSaidas").value(1350.00))
				.andExpect(jsonPath("$.naoCategorizado").value(100.00))
				.andExpect(jsonPath("$.saidasPorCategoria", hasSize(3)))
				.andExpect(jsonPath("$.saidasPorCategoria[0].categoria").value("ALIMENTACAO"))
				.andExpect(jsonPath("$.saidasPorCategoria[0].total").value(500.00))
				.andExpect(jsonPath("$.saidasPorCategoria[0].percentual").value(37.0))
				.andExpect(jsonPath("$.saidasPorCategoria[1].categoria").value("SAQUE"))
				.andExpect(jsonPath("$.saidasPorCategoria[1].percentual").value(37.0))
				.andExpect(jsonPath("$.saidasPorCategoria[2].categoria").value("TRANSPORTE"))
				.andExpect(jsonPath("$.saidasPorCategoria[2].percentual").value(18.5))
				.andExpect(jsonPath("$.analiseGeradaPorIa").value(false))
				.andExpect(jsonPath("$.analise").value("Em " + mesAtualBr()
						+ " você recebeu R$ 3.000,00 e gastou R$ 1.350,00."
						+ " Sua maior categoria de gasto foi Alimentação (37,0%)."));
	}

	@Test
	void reaproveitaAAnaliseEmCacheEGeraDeNovoDepoisDeNovaMovimentacao() throws Exception {
		Cliente cliente = novoCliente("Otto Cache");
		depositar(cliente, "100.00");
		aguardarTudoCategorizado(cliente);

		resumo(cliente, mesAtual()).andExpect(status().isOk());
		Object primeiraGeracao = geradoEm(cliente);
		resumo(cliente, mesAtual()).andExpect(status().isOk());
		assertThat(geradoEm(cliente)).isEqualTo(primeiraGeracao);

		depositar(cliente, "50.00");
		aguardarTudoCategorizado(cliente);
		resumo(cliente, mesAtual())
				.andExpect(jsonPath("$.totalEntradas").value(150.00))
				.andExpect(jsonPath("$.analise").value("Em " + mesAtualBr()
						+ " você recebeu R$ 150,00 e gastou R$ 0,00."));
		assertThat(geradoEm(cliente)).isNotEqualTo(primeiraGeracao);
	}

	@Test
	void mesSemLancamentos() throws Exception {
		Cliente cliente = novoCliente("Paula Vazio");

		resumo(cliente, "2026-01")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.mes").value("2026-01"))
				.andExpect(jsonPath("$.totalEntradas").value(0.00))
				.andExpect(jsonPath("$.totalSaidas").value(0.00))
				.andExpect(jsonPath("$.naoCategorizado").value(0.00))
				.andExpect(jsonPath("$.saidasPorCategoria", hasSize(0)))
				.andExpect(jsonPath("$.analise").value("Não houve movimentações neste mês."))
				.andExpect(jsonPath("$.analiseGeradaPorIa").value(false));
	}

	@Test
	void mesFuturoRetorna400() throws Exception {
		Cliente cliente = novoCliente("Quim Futuro");
		String proximo = YearMonth.now(FusoHorario.SAO_PAULO).plusMonths(1).toString();

		resumo(cliente, proximo)
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.codigo").value("DADOS_INVALIDOS"));
	}

	@Test
	void mesEmFormatoInvalidoRetorna400() throws Exception {
		Cliente cliente = novoCliente("Rita Formato");

		resumo(cliente, "2026-13").andExpect(status().isBadRequest());
		resumo(cliente, "12/2026").andExpect(status().isBadRequest());
	}

	@Test
	void semMesUsaOMesAtual() throws Exception {
		Cliente cliente = novoCliente("Saulo Atual");

		mockMvc.perform(get("/api/v1/contas/me/resumo").header(HttpHeaders.AUTHORIZATION, cliente.bearer()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.mes").value(mesAtual()));
	}

	private org.springframework.test.web.servlet.ResultActions resumo(Cliente cliente, String mes) throws Exception {
		return mockMvc.perform(get("/api/v1/contas/me/resumo?mes=" + mes)
				.header(HttpHeaders.AUTHORIZATION, cliente.bearer()));
	}

	private void pixComDescricao(Cliente origem, String chave, String valor, String descricao) throws Exception {
		mockMvc.perform(post("/api/v1/transferencias/pix").header(HttpHeaders.AUTHORIZATION, origem.bearer())
				.header("Idempotency-Key", UUID.randomUUID().toString())
				.contentType(MediaType.APPLICATION_JSON)
				.content("{ \"chaveDestino\": \"" + chave + "\", \"valor\": " + valor + ", \"descricao\": \""
						+ descricao + "\" }"))
				.andExpect(status().isCreated());
	}

	private void sacar(Cliente cliente, String valor) throws Exception {
		mockMvc.perform(post("/api/v1/saques").header(HttpHeaders.AUTHORIZATION, cliente.bearer())
				.header("Idempotency-Key", UUID.randomUUID().toString())
				.contentType(MediaType.APPLICATION_JSON).content("{ \"valor\": " + valor + " }"))
				.andExpect(status().isCreated());
	}

	private void aguardarTudoCategorizado(Cliente cliente) {
		await().atMost(Duration.ofSeconds(20)).until(() -> jdbcTemplate.queryForObject("""
				select count(*) from lancamento
				where categoria is null and conta_id = (select id from conta where usuario_id = ?)
				""", Integer.class, cliente.usuarioId()) == 0);
	}

	private Object geradoEm(Cliente cliente) {
		return jdbcTemplate.queryForObject("""
				select gerado_em from resumo_mensal
				where conta_id = (select id from conta where usuario_id = ?) and mes = ?
				""", Object.class, cliente.usuarioId(), mesAtual());
	}

	private static String mesAtual() {
		return YearMonth.now(FusoHorario.SAO_PAULO).toString();
	}

	private static String mesAtualBr() {
		YearMonth mes = YearMonth.now(FusoHorario.SAO_PAULO);
		return String.format("%02d/%d", mes.getMonthValue(), mes.getYear());
	}

}
