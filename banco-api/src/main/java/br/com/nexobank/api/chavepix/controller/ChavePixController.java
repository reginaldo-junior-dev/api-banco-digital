package br.com.nexobank.api.chavepix.controller;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import br.com.nexobank.api.auth.model.UsuarioAutenticado;
import br.com.nexobank.api.chavepix.dto.ChavePixResponse;
import br.com.nexobank.api.chavepix.dto.ConsultaChavePixResponse;
import br.com.nexobank.api.chavepix.dto.CriarChavePixRequest;
import br.com.nexobank.api.chavepix.service.ChavePixService;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/chaves-pix")
public class ChavePixController {

	private final ChavePixService chavePixService;

	public ChavePixController(ChavePixService chavePixService) {
		this.chavePixService = chavePixService;
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	public ChavePixResponse criar(@AuthenticationPrincipal UsuarioAutenticado usuario,
			@Valid @RequestBody CriarChavePixRequest request) {
		return chavePixService.criar(usuario.id(), request.tipo(), request.valor());
	}

	@GetMapping
	public List<ChavePixResponse> listar(@AuthenticationPrincipal UsuarioAutenticado usuario) {
		return chavePixService.listar(usuario.id());
	}

	@DeleteMapping("/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void apagar(@AuthenticationPrincipal UsuarioAutenticado usuario, @PathVariable UUID id) {
		chavePixService.apagar(usuario.id(), id);
	}

	@GetMapping("/consulta/{valor}")
	public ConsultaChavePixResponse consultar(@PathVariable String valor) {
		return chavePixService.consultar(valor);
	}

}
