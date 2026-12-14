package br.com.nexobank.api.config;

import java.io.IOException;
import java.util.List;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import br.com.nexobank.api.auth.service.JwtService;

/**
 * Lê o header "Authorization: Bearer <token>". Token ausente, inválido ou expirado
 * não autentica; quem devolve o 401 é o AuthenticationEntryPoint.
 */
public class JwtAuthenticationFilter extends OncePerRequestFilter {

	private static final String PREFIXO = "Bearer ";

	private final JwtService jwtService;

	public JwtAuthenticationFilter(JwtService jwtService) {
		this.jwtService = jwtService;
	}

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException {
		String header = request.getHeader(HttpHeaders.AUTHORIZATION);
		if (header != null && header.startsWith(PREFIXO)) {
			jwtService.validar(header.substring(PREFIXO.length()).trim()).ifPresent(usuario -> {
				var authentication = new UsernamePasswordAuthenticationToken(usuario, null,
						List.of(new SimpleGrantedAuthority("ROLE_" + usuario.perfil().name())));
				SecurityContextHolder.getContext().setAuthentication(authentication);
			});
		}
		chain.doFilter(request, response);
	}

}
