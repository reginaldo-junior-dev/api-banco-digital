package br.com.nexobank.api.auth.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Service;

import com.auth0.jwt.JWT;
import com.auth0.jwt.JWTVerifier;
import com.auth0.jwt.algorithms.Algorithm;
import com.auth0.jwt.exceptions.JWTVerificationException;
import com.auth0.jwt.interfaces.DecodedJWT;

import br.com.nexobank.api.auth.model.UsuarioAutenticado;
import br.com.nexobank.api.config.JwtProperties;
import br.com.nexobank.api.usuario.model.Perfil;
import br.com.nexobank.api.usuario.model.Usuario;

@Service
public class JwtService {

	static final Duration VALIDADE = Duration.ofMinutes(60);
	static final String CLAIM_PERFIL = "perfil";

	private final Algorithm algoritmo;
	private final JWTVerifier verificador;
	private final Clock clock;

	public JwtService(JwtProperties properties, Clock clock) {
		this.algoritmo = Algorithm.HMAC256(properties.secret());
		this.clock = clock;
		// Verifica a expiração com o mesmo Clock da aplicação (permite fixar o horário nos testes).
		this.verificador = ((JWTVerifier.BaseVerification) JWT.require(algoritmo)).build(clock);
	}

	public TokenGerado gerar(Usuario usuario) {
		Instant agora = clock.instant().truncatedTo(ChronoUnit.SECONDS);
		Instant expiraEm = agora.plus(VALIDADE);
		String token = JWT.create()
				.withSubject(usuario.getId().toString())
				.withClaim(CLAIM_PERFIL, usuario.getPerfil().name())
				.withIssuedAt(agora)
				.withExpiresAt(expiraEm)
				.sign(algoritmo);
		return new TokenGerado(token, expiraEm);
	}

	public Optional<UsuarioAutenticado> validar(String token) {
		try {
			DecodedJWT jwt = verificador.verify(token);
			return Optional.of(new UsuarioAutenticado(
					UUID.fromString(jwt.getSubject()),
					Perfil.valueOf(jwt.getClaim(CLAIM_PERFIL).asString())));
		} catch (JWTVerificationException | IllegalArgumentException | NullPointerException e) {
			return Optional.empty();
		}
	}

	public record TokenGerado(String token, Instant expiraEm) {
	}

}
