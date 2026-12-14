package br.com.nexobank.api.auth.dto;

import java.time.OffsetDateTime;

public record TokenResponse(String token, String tipo, OffsetDateTime expiraEm) {
}
