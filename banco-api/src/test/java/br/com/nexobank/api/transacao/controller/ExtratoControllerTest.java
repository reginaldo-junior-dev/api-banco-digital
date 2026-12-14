package br.com.nexobank.api.transacao.controller;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;

import br.com.nexobank.api.IntegrationTest;
import br.com.nexobank.api.shared.util.FusoHorario;

class ExtratoControllerTest extends IntegrationTest {

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@Test
	void listaDoMaisRecenteParaOMaisAntigoComFormatoDePagina() throws Exception {
		Cliente cliente = novoCliente("Dani Extrato");
		depositar(cliente, "10.00");
		depositar(cliente, "20.00");
		depositar(cliente, "30.00");

		mockMvc.perform(get("/api/v1/contas/me/extrato").header(HttpHeaders.AUTHORIZATION, cliente.bearer()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.conteudo", hasSize(3)))
				.andExpect(jsonPath("$.conteudo[0].valor").value(30.00))
				.andExpect(jsonPath("$.conteudo[0].saldoApos").value(60.00))
				.andExpect(jsonPath("$.conteudo[2].valor").value(10.00))
				.andExpect(jsonPath("$.conteudo[0].tipo").value("CREDITO"))
				.andExpect(jsonPath("$.conteudo[0].tipoMovimento").value("DEPOSITO"))
				.andExpect(jsonPath("$.conteudo[0].transacaoId").isNotEmpty())
				.andExpect(jsonPath("$.conteudo[0].contraparte").value(nullValue()))
				.andExpect(jsonPath("$.conteudo[0].categoria").value(nullValue()))
				.andExpect(jsonPath("$.conteudo[0].categoriaOrigem").value(nullValue()))
				.andExpect(jsonPath("$.pagina").value(0))
				.andExpect(jsonPath("$.tamanho").value(20))
				.andExpect(jsonPath("$.totalElementos").value(3))
				.andExpect(jsonPath("$.totalPaginas").value(1));
	}

	@Test
	void paginaComTamanhoInformado() throws Exception {
		Cliente cliente = novoCliente("Edu Paginado");
		depositar(cliente, "10.00");
		depositar(cliente, "20.00");
		depositar(cliente, "30.00");

		mockMvc.perform(get("/api/v1/contas/me/extrato?page=1&size=2")
						.header(HttpHeaders.AUTHORIZATION, cliente.bearer()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.conteudo", hasSize(1)))
				.andExpect(jsonPath("$.conteudo[0].valor").value(10.00))
				.andExpect(jsonPath("$.pagina").value(1))
				.andExpect(jsonPath("$.tamanho").value(2))
				.andExpect(jsonPath("$.totalPaginas").value(2));
	}

	@Test
	void padraoSaoOsUltimos30DiasEIntervaloExplicitoTrazOsAntigos() throws Exception {
		Cliente cliente = novoCliente("Fred Antigo");
		depositar(cliente, "10.00");
		depositar(cliente, "20.00");
		LocalDate hoje = LocalDate.now(FusoHorario.SAO_PAULO);
		// Leva o depósito de 10,00 para 40 dias atrás (meio-dia em São Paulo).
		OffsetDateTime antigo = hoje.minusDays(40).atTime(12, 0).atZone(FusoHorario.SAO_PAULO).toOffsetDateTime()
				.withOffsetSameInstant(ZoneOffset.UTC);
		jdbcTemplate.update("""
				update lancamento set criado_em = ?, atualizado_em = ?
				where valor = 10.00 and conta_id = (select c.id from conta c where c.usuario_id = ?)
				""", antigo, antigo, cliente.usuarioId());

		mockMvc.perform(get("/api/v1/contas/me/extrato").header(HttpHeaders.AUTHORIZATION, cliente.bearer()))
				.andExpect(jsonPath("$.conteudo", hasSize(1)))
				.andExpect(jsonPath("$.conteudo[0].valor").value(20.00));

		mockMvc.perform(get("/api/v1/contas/me/extrato?inicio=" + hoje.minusDays(45) + "&fim=" + hoje)
						.header(HttpHeaders.AUTHORIZATION, cliente.bearer()))
				.andExpect(jsonPath("$.conteudo", hasSize(2)));
	}

	@Test
	void intervaloMaiorQue90DiasRetorna400() throws Exception {
		Cliente cliente = novoCliente("Gabi Intervalo");
		LocalDate fim = LocalDate.now(FusoHorario.SAO_PAULO);

		mockMvc.perform(get("/api/v1/contas/me/extrato?inicio=" + fim.minusDays(89) + "&fim=" + fim)
						.header(HttpHeaders.AUTHORIZATION, cliente.bearer()))
				.andExpect(status().isOk());
		mockMvc.perform(get("/api/v1/contas/me/extrato?inicio=" + fim.minusDays(90) + "&fim=" + fim)
						.header(HttpHeaders.AUTHORIZATION, cliente.bearer()))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.codigo").value("DADOS_INVALIDOS"));
	}

	@Test
	void inicioDepoisDoFimRetorna400() throws Exception {
		Cliente cliente = novoCliente("Hugo Datas");

		mockMvc.perform(get("/api/v1/contas/me/extrato?inicio=2026-12-10&fim=2026-12-01")
						.header(HttpHeaders.AUTHORIZATION, cliente.bearer()))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.codigo").value("DADOS_INVALIDOS"))
				.andExpect(jsonPath("$.campos[*].campo", hasItem("inicio")));
	}

	@Test
	void paginacaoForaDosLimitesRetorna400() throws Exception {
		Cliente cliente = novoCliente("Ivo Pagina");

		mockMvc.perform(get("/api/v1/contas/me/extrato?size=101").header(HttpHeaders.AUTHORIZATION, cliente.bearer()))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.codigo").value("DADOS_INVALIDOS"))
				.andExpect(jsonPath("$.campos[*].campo", hasItem("size")));
		mockMvc.perform(get("/api/v1/contas/me/extrato?page=-1").header(HttpHeaders.AUTHORIZATION, cliente.bearer()))
				.andExpect(status().isBadRequest());
	}

	@Test
	void dataEmFormatoInvalidoRetorna400() throws Exception {
		Cliente cliente = novoCliente("Juju Formato");

		mockMvc.perform(get("/api/v1/contas/me/extrato?inicio=01-12-2026")
						.header(HttpHeaders.AUTHORIZATION, cliente.bearer()))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.codigo").value("DADOS_INVALIDOS"));
	}

	@Test
	void cadaClienteVeSoOProprioExtrato() throws Exception {
		Cliente um = novoCliente("Leo Um");
		Cliente dois = novoCliente("Mia Dois");
		depositar(um, "11.00");
		depositar(dois, "22.00");

		mockMvc.perform(get("/api/v1/contas/me/extrato").header(HttpHeaders.AUTHORIZATION, dois.bearer()))
				.andExpect(jsonPath("$.conteudo", hasSize(1)))
				.andExpect(jsonPath("$.conteudo[0].valor").value(22.00));
	}

}
