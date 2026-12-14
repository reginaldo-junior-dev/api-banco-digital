package br.com.nexobank.api.shared.idempotencia;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.HexFormat;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.regex.Pattern;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import tools.jackson.databind.json.JsonMapper;

/**
 * Idempotência das operações que alteram saldo (seção 7.2).
 *
 * <p>Fluxo, todo na mesma transação da operação:
 * <ol>
 * <li>procura (chave, usuário);</li>
 * <li>existe com o mesmo hash → devolve a resposta gravada, sem executar nada;</li>
 * <li>existe com hash diferente → 422 IDEMPOTENCY_KEY_REUTILIZADA;</li>
 * <li>não existe → executa a operação e grava a chave com a resposta de sucesso.</li>
 * </ol>
 * Se a operação falhar, a exceção desfaz a transação e a chave não é gravada: o cliente pode tentar de novo.
 *
 * <p>Requisições simultâneas com a mesma chave: antes de consultar a chave, a transação pega um lock consultivo
 * do Postgres ({@code pg_advisory_xact_lock}) para (usuário + chave). A segunda requisição espera a primeira
 * terminar e então encontra a chave gravada, devolvendo exatamente a mesma resposta (sem executar nada).
 * O lock é liberado sozinho no commit ou rollback.
 *
 * <p>Rede de segurança: se mesmo assim a gravação falhar na PK, a transação (com a operação) é desfeita e a
 * resposta gravada pela outra requisição é relida.
 */
@Service
public class IdempotenciaService {

	private static final Pattern UUID_CANONICO =
			Pattern.compile("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$");

	private final ChaveIdempotenciaRepository repository;
	private final TransactionTemplate transactionTemplate;
	private final JdbcTemplate jdbcTemplate;
	private final JsonMapper jsonMapper;
	private final Clock clock;

	public IdempotenciaService(ChaveIdempotenciaRepository repository, PlatformTransactionManager transactionManager,
			JdbcTemplate jdbcTemplate, JsonMapper jsonMapper, Clock clock) {
		this.repository = repository;
		this.transactionTemplate = new TransactionTemplate(transactionManager);
		this.jdbcTemplate = jdbcTemplate;
		this.jsonMapper = jsonMapper;
		this.clock = clock;
	}

	public <T> RespostaIdempotente<T> executar(String chaveHeader, UUID usuarioId, String metodo, String caminho,
			Object corpoRequisicao, Class<T> tipoResposta, HttpStatus statusSucesso, Supplier<T> operacao) {
		ChaveIdempotenciaId id = new ChaveIdempotenciaId(validarChave(chaveHeader), usuarioId);
		String hash = hash(metodo, caminho, corpoRequisicao);

		try {
			return transactionTemplate.execute(tx -> {
				travarChave(id);
				return repository.findById(id)
						.map(existente -> repetir(existente, hash, tipoResposta))
						.orElseGet(() -> {
							T resposta = operacao.get();
							repository.saveAndFlush(novaChave(id, hash, statusSucesso, resposta));
							return new RespostaIdempotente<>(statusSucesso.value(), resposta);
						});
			});
		} catch (DataIntegrityViolationException e) {
			// Outra requisição com a mesma chave gravou primeiro; esta transação (e a operação) foi desfeita.
			return transactionTemplate.execute(tx -> repository.findById(id)
					.map(existente -> repetir(existente, hash, tipoResposta))
					.orElseThrow(() -> e));
		}
	}

	/**
	 * Lock consultivo de transação para (usuário + chave): serializa requisições com a mesma chave e é liberado
	 * no fim da transação. Os dois UUIDs são reduzidos a um bigint; uma colisão só serializaria requisições
	 * que poderiam correr em paralelo, sem afetar a correção.
	 */
	private void travarChave(ChaveIdempotenciaId id) {
		long chaveDoLock = id.chave().getMostSignificantBits() ^ id.chave().getLeastSignificantBits()
				^ Long.rotateLeft(id.usuarioId().getMostSignificantBits() ^ id.usuarioId().getLeastSignificantBits(), 32);
		jdbcTemplate.query("select pg_advisory_xact_lock(?)", rs -> null, chaveDoLock);
	}

	private <T> RespostaIdempotente<T> repetir(ChaveIdempotencia existente, String hash, Class<T> tipoResposta) {
		if (!existente.getHashRequisicao().equals(hash)) {
			throw new IdempotencyKeyReutilizadaException();
		}
		return new RespostaIdempotente<>(existente.getStatusHttp(),
				jsonMapper.readValue(existente.getCorpoResposta(), tipoResposta));
	}

	private ChaveIdempotencia novaChave(ChaveIdempotenciaId id, String hash, HttpStatus status, Object resposta) {
		ChaveIdempotencia chave = new ChaveIdempotencia();
		chave.setId(id);
		chave.setHashRequisicao(hash);
		chave.setStatusHttp(status.value());
		chave.setCorpoResposta(jsonMapper.writeValueAsString(resposta));
		chave.setCriadaEm(OffsetDateTime.now(clock));
		return chave;
	}

	private static UUID validarChave(String chaveHeader) {
		if (chaveHeader == null || !UUID_CANONICO.matcher(chaveHeader.trim()).matches()) {
			throw new IdempotencyKeyInvalidaException();
		}
		return UUID.fromString(chaveHeader.trim());
	}

	/** SHA-256 de método + caminho + corpo (o DTO serializado de novo, estável a espaços e formatação). */
	private String hash(String metodo, String caminho, Object corpo) {
		String conteudo = metodo + " " + caminho + "\n" + jsonMapper.writeValueAsString(corpo);
		try {
			byte[] digest = MessageDigest.getInstance("SHA-256").digest(conteudo.getBytes(StandardCharsets.UTF_8));
			return HexFormat.of().formatHex(digest);
		} catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException("SHA-256 indisponível", e);
		}
	}

	public record RespostaIdempotente<T>(int status, T corpo) {
	}

}
