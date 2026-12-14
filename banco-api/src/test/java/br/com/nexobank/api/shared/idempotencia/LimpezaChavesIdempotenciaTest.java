package br.com.nexobank.api.shared.idempotencia;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import br.com.nexobank.api.IntegrationTest;

class LimpezaChavesIdempotenciaTest extends IntegrationTest {

	@Autowired
	private LimpezaChavesIdempotencia limpeza;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@AfterEach
	void restaurarRelogio() {
		relogio.restaurar();
	}

	@Test
	void apagaChavesComMaisDe24hEMantemAsRecentes() throws Exception {
		LocalDateTime inicio = LocalDateTime.of(2026, 12, 14, 10, 0);
		relogio.fixar(inicio);
		Cliente cliente = novoCliente("Ivo Limpeza");
		depositar(cliente, "10.00").andExpect(status().isCreated());

		relogio.fixar(inicio.plusHours(23));
		cliente = renovarToken(cliente);
		depositar(cliente, "20.00").andExpect(status().isCreated());

		relogio.fixar(inicio.plusHours(25));
		limpeza.limpar();

		// A de 25h atrás foi apagada; a de 2h atrás ficou.
		assertThat(chavesDoUsuario(cliente.usuarioId())).isEqualTo(1);
		relogio.avancar(Duration.ofHours(23));
		limpeza.limpar();
		assertThat(chavesDoUsuario(cliente.usuarioId())).isZero();
	}

	private int chavesDoUsuario(UUID usuarioId) {
		return jdbcTemplate.queryForObject("select count(*) from chave_idempotencia where usuario_id = ?",
				Integer.class, usuarioId);
	}

}
