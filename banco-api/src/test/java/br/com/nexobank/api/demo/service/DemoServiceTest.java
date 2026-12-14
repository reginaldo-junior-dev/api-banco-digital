package br.com.nexobank.api.demo.service;

import static br.com.nexobank.api.DadosTeste.loginJson;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;

import com.jayway.jsonpath.JsonPath;

import br.com.nexobank.api.IntegrationTest;
import br.com.nexobank.api.conta.repository.ContaRepository;
import br.com.nexobank.api.usuario.repository.UsuarioRepository;

/** Seção 16.5: seed único dos usuários demo e reset diário com o Clock fixado. */
class DemoServiceTest extends IntegrationTest {

	private static final String ANA = "ana@demo.nexobank.dev";
	private static final String BRUNO = "bruno@demo.nexobank.dev";

	@Autowired
	private DemoService demoService;

	@Autowired
	private UsuarioRepository usuarioRepository;

	@Autowired
	private ContaRepository contaRepository;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@AfterEach
	void restaurarRelogio() {
		relogio.restaurar();
	}

	@Test
	void criaOsUsuariosDemoUmaUnicaVezComSaldoEChavePix() {
		demoService.criarUsuariosSeNaoExistirem();
		demoService.criarUsuariosSeNaoExistirem();

		assertThat(jdbcTemplate.queryForObject("select count(*) from usuario where email in (?, ?)",
				Integer.class, ANA, BRUNO)).isEqualTo(2);
		assertThat(saldo(ANA)).isEqualByComparingTo("5000.00");
		assertThat(saldo(BRUNO)).isEqualByComparingTo("1000.00");
		assertThat(quantidade("select count(*) from chave_pix where valor in (?, ?) and tipo = 'EMAIL'"))
				.isEqualTo(2);
		// Um único depósito de saldo inicial por usuário (os de ajuste do reset não entram nesta conta).
		assertThat(quantidade("""
				select count(*) from lancamento l
				join transacao t on t.id = l.transacao_id
				join conta c on c.id = l.conta_id join usuario u on u.id = c.usuario_id
				where u.email in (?, ?) and l.tipo_movimento = 'DEPOSITO'
				  and t.descricao = 'Saldo inicial da demonstração'
				""")).isEqualTo(2);
	}

	@Test
	void resetDiarioDevolveOsSaldosIniciaisComLancamentoDeAjuste() throws Exception {
		demoService.criarUsuariosSeNaoExistirem();
		relogio.fixar(LocalDateTime.of(2026, 12, 15, 14, 0));
		String tokenAna = login(ANA);

		// A Ana manda um Pix para o Bruno e saca: os saldos saem dos valores iniciais.
		mockMvc.perform(post("/api/v1/transferencias/pix").header(HttpHeaders.AUTHORIZATION, tokenAna)
				.header("Idempotency-Key", UUID.randomUUID().toString())
				.contentType(MediaType.APPLICATION_JSON)
				.content("{ \"chaveDestino\": \"" + BRUNO + "\", \"valor\": 300.00 }"))
				.andExpect(status().isCreated());
		mockMvc.perform(post("/api/v1/saques").header(HttpHeaders.AUTHORIZATION, tokenAna)
				.header("Idempotency-Key", UUID.randomUUID().toString())
				.contentType(MediaType.APPLICATION_JSON).content("{ \"valor\": 200.00 }"))
				.andExpect(status().isCreated());
		assertThat(saldo(ANA)).isNotEqualByComparingTo("5000.00");
		assertThat(saldo(BRUNO)).isNotEqualByComparingTo("1000.00");

		relogio.fixar(LocalDateTime.of(2026, 12, 16, 4, 0));
		int ajustesAntes = ajustes();
		int eventosAntes = quantidade("select count(*) from outbox_evento");
		demoService.resetarSaldos();

		assertThat(saldo(ANA)).isEqualByComparingTo("5000.00");
		assertThat(saldo(BRUNO)).isEqualByComparingTo("1000.00");
		assertThat(ajustes()).isEqualTo(ajustesAntes + 2);
		assertThat(quantidade("select count(*) from outbox_evento")).isEqualTo(eventosAntes + 2);

		// Sem diferença, o reset não cria lançamento.
		demoService.resetarSaldos();
		assertThat(ajustes()).isEqualTo(ajustesAntes + 2);
	}

	private String login(String email) throws Exception {
		String resposta = mockMvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
				.content(loginJson(email, "demo12345")))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();
		return "Bearer " + JsonPath.read(resposta, "$.token");
	}

	private java.math.BigDecimal saldo(String email) {
		UUID usuarioId = usuarioRepository.findByEmail(email).orElseThrow().getId();
		return contaRepository.findByUsuarioId(usuarioId).orElseThrow().getSaldo();
	}

	private int ajustes() {
		return quantidade("select count(*) from transacao where descricao = 'Ajuste diário da demonstração'");
	}

	private int quantidade(String sql) {
		List<Object> argumentos = sql.contains("?") ? List.of(ANA, BRUNO) : List.of();
		return jdbcTemplate.queryForObject(sql, Integer.class, argumentos.toArray());
	}

}
