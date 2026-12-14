package br.com.nexobank.api.auth.model;

import java.util.UUID;

import br.com.nexobank.api.usuario.model.Perfil;

/**
 * Principal colocado no SecurityContext a partir das claims do token.
 */
public record UsuarioAutenticado(UUID id, Perfil perfil) {
}
