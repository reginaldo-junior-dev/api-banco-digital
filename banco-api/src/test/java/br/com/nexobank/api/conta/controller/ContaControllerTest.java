package br.com.nexobank.api.conta.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;

import br.com.nexobank.api.IntegrationTest;

class ContaControllerTest extends IntegrationTest {

	@Test
	void devolveAContaDoUsuarioLogado() throws Exception {
		Cliente cliente = novoCliente("Nina Ramos Prado");
		depositar(cliente, "150.00").andExpect(status().isCreated());

		mockMvc.perform(get("/api/v1/contas/me").header(HttpHeaders.AUTHORIZATION, cliente.bearer()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.id").isNotEmpty())
				.andExpect(jsonPath("$.agencia").value("0001"))
				.andExpect(jsonPath("$.numero").value(cliente.numeroConta()))
				.andExpect(jsonPath("$.saldo").value(150.00))
				.andExpect(jsonPath("$.status").value("ATIVA"))
				.andExpect(jsonPath("$.titular").value("Nina Ramos Prado"));
	}

}
