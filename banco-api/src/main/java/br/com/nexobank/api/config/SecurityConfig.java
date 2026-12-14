package br.com.nexobank.api.config;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.servlet.HandlerExceptionResolver;

import br.com.nexobank.api.auth.service.JwtService;
import br.com.nexobank.api.usuario.model.Perfil;

@Configuration
public class SecurityConfig {

	private static final String[] ROTAS_PUBLICAS = {
			"/api/v1/auth/**",
			"/swagger-ui.html",
			"/swagger-ui/**",
			"/v3/api-docs/**",
			"/actuator/health",
			"/error"
	};

	private final JwtService jwtService;
	private final HandlerExceptionResolver exceptionResolver;

	public SecurityConfig(JwtService jwtService,
			@Qualifier("handlerExceptionResolver") HandlerExceptionResolver exceptionResolver) {
		this.jwtService = jwtService;
		this.exceptionResolver = exceptionResolver;
	}

	@Bean
	public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
		return http
				.csrf(AbstractHttpConfigurer::disable)
				.httpBasic(AbstractHttpConfigurer::disable)
				.formLogin(AbstractHttpConfigurer::disable)
				.sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
				.authorizeHttpRequests(auth -> auth
						.requestMatchers(ROTAS_PUBLICAS).permitAll()
						.requestMatchers("/api/v1/admin/**").hasRole(Perfil.ADMIN.name())
						.anyRequest().hasRole(Perfil.CLIENTE.name()))
				// 401 e 403 passam pelo GlobalExceptionHandler para sair em ProblemDetail.
				.exceptionHandling(e -> e
						.authenticationEntryPoint((request, response, ex) ->
								exceptionResolver.resolveException(request, response, null, ex))
						.accessDeniedHandler((request, response, ex) ->
								exceptionResolver.resolveException(request, response, null, ex)))
				.addFilterBefore(new JwtAuthenticationFilter(jwtService), UsernamePasswordAuthenticationFilter.class)
				.build();
	}

	@Bean
	public PasswordEncoder passwordEncoder() {
		return new BCryptPasswordEncoder();
	}

}
