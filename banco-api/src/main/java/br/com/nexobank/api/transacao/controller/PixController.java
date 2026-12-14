package br.com.nexobank.api.transacao.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import br.com.nexobank.api.auth.model.UsuarioAutenticado;
import br.com.nexobank.api.shared.idempotencia.IdempotenciaService;
import br.com.nexobank.api.shared.idempotencia.IdempotenciaService.RespostaIdempotente;
import br.com.nexobank.api.transacao.dto.PixRequest;
import br.com.nexobank.api.transacao.dto.TransacaoResponse;
import br.com.nexobank.api.transacao.service.PixService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/transferencias")
@Tag(name = "Pix", description = "Transferência entre contas por chave Pix (perfil CLIENTE). "
		+ "Exige o header Idempotency-Key.")
public class PixController {

	private final PixService pixService;
	private final IdempotenciaService idempotenciaService;

	public PixController(PixService pixService, IdempotenciaService idempotenciaService) {
		this.pixService = pixService;
		this.idempotenciaService = idempotenciaService;
	}

	@PostMapping("/pix")
	@Operation(summary = "Faz um Pix",
			description = """
					Regras, validadas nesta ordem (a primeira que falhar define o erro):
					1. a chave existe; 2. o destino não é a própria conta; 3. limite de R$ 5.000,00 por operação;
					4. das 20:00 às 05:59 (Brasília), máximo de R$ 1.000,00; 5. conta de origem ativa;
					6. conta de destino ativa; 7. limite diário de R$ 10.000,00 em Pix enviados; 8. saldo suficiente.
					Depois do Pix, o worker envia um e-mail para cada lado (veja o Mailpit) e o lançamento
					é categorizado em segundo plano.""")
	@ApiResponse(responseCode = "201", description = "Pix realizado (saldoAtual é o da conta de origem)")
	@ApiResponse(responseCode = "400", description = "DADOS_INVALIDOS ou IDEMPOTENCY_KEY_INVALIDA")
	@ApiResponse(responseCode = "404", description = "CHAVE_PIX_NAO_ENCONTRADA")
	@ApiResponse(responseCode = "422", description = "TRANSFERENCIA_PARA_PROPRIA_CONTA, LIMITE_POR_OPERACAO_EXCEDIDO, "
			+ "LIMITE_NOTURNO_EXCEDIDO, CONTA_BLOQUEADA, CONTA_DESTINO_INDISPONIVEL, LIMITE_DIARIO_EXCEDIDO, "
			+ "SALDO_INSUFICIENTE ou IDEMPOTENCY_KEY_REUTILIZADA")
	public ResponseEntity<TransacaoResponse> transferir(@AuthenticationPrincipal UsuarioAutenticado usuario,
			@Parameter(description = OperacaoController.DESCRICAO_IDEMPOTENCY_KEY,
					example = "9a8b7c6d-5e4f-4a3b-8c2d-1e0f9a8b7c6d")
			@RequestHeader(value = OperacaoController.IDEMPOTENCY_KEY, required = false) String idempotencyKey,
			@Valid @RequestBody PixRequest request, HttpServletRequest http) {
		RespostaIdempotente<TransacaoResponse> resposta = idempotenciaService.executar(idempotencyKey, usuario.id(),
				http.getMethod(), http.getRequestURI(), request, TransacaoResponse.class, HttpStatus.CREATED,
				() -> pixService.transferir(usuario.id(), request.chaveDestino(), request.valor(),
						request.descricao()));
		return ResponseEntity.status(resposta.status()).body(resposta.corpo());
	}

}
