# Sequência: do Pix ao e-mail

Caminho completo de um Pix, da requisição até os e-mails no Mailpit e a categorização do lançamento.

```mermaid
sequenceDiagram
    autonumber
    actor C as Cliente
    participant API as banco-api
    participant DB as PostgreSQL (banco)
    participant PUB as OutboxPublisher
    participant MQ as RabbitMQ
    participant W as notificacao-worker
    participant DBN as PostgreSQL (notificacao)
    participant MP as Mailpit
    participant CAT as Consumer de categorização

    C->>API: POST /transferencias/pix (Bearer + Idempotency-Key)
    API->>DB: BEGIN
    API->>DB: pg_advisory_xact_lock(usuário + chave)
    API->>DB: busca chave_idempotencia
    alt chave já usada com o mesmo corpo
        DB-->>API: resposta gravada
        API-->>C: 201 (mesma resposta, nada é executado)
    else chave nova
        API->>DB: id da conta da chave de destino e da conta de origem (só ids)
        Note over API: regras 1-4: chave existe, não é a própria conta,<br/>limite por operação, limite noturno
        API->>DB: SELECT ... FOR UPDATE nas 2 contas, em ordem crescente de id
        Note over API: regras 5-8 (lidas depois do lock): origem ativa,<br/>destino ativo, limite diário, saldo
        API->>DB: atualiza saldos, grava transação e 2 lançamentos
        API->>DB: grava evento TRANSACAO_CONCLUIDA na outbox_evento
        API->>DB: grava chave_idempotencia com a resposta
        API->>DB: COMMIT
        API-->>C: 201 TransacaoResponse
    end

    loop a cada 2 segundos
        PUB->>DB: pendentes (FOR UPDATE SKIP LOCKED, até 50)
        PUB->>MQ: publica em banco.eventos (transacao.concluida)
        MQ-->>PUB: confirm (ack)
        PUB->>DB: marca publicado_em
    end

    par notificação
        MQ->>W: notificacao.transacao-concluida
        W->>DBN: evento já processado? (evento_processado)
        W->>MP: e-mail "Pix de R$ 50,00 enviado" (origem)
        W->>MP: e-mail "Você recebeu um Pix de R$ 50,00" (destino)
        W->>DBN: grava 2 notificações + evento_processado
        W-->>MQ: ack
    and categorização
        MQ->>CAT: categorizacao.transacao-concluida
        Note over CAT: PIX_ENVIADO com descrição: regra ou IA (timeout 10s)<br/>PIX_RECEBIDO: RECEITA
        CAT->>DB: grava evento_processado e atualiza os lançamentos<br/>(FOR UPDATE; nunca sobrescreve USUARIO)
        CAT-->>MQ: ack
    end

    Note over MQ,W: Se o processamento falhar: novas tentativas em 1s, 2s e 4s.<br/>Esgotadas, a mensagem vai para a DLQ da fila.
```
