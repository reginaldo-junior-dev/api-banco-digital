# Arquitetura

Dois serviços Spring Boot independentes que conversam só por mensagens (RabbitMQ). Cada um tem o seu próprio
database no mesmo PostgreSQL.

```mermaid
flowchart LR
    cliente([Cliente / Swagger UI])

    subgraph api["banco-api (porta 8080)"]
        rest[Controllers REST<br/>JWT + perfis]
        servicos[Services<br/>lock pessimista + idempotência]
        outbox[(outbox_evento)]
        publisher[OutboxPublisher<br/>a cada 2s, publisher confirms]
        categ[Consumer de categorização<br/>regra ou IA]
        resumo[Resumo mensal<br/>análise em cache]
    end

    subgraph pg["PostgreSQL 16"]
        dbbanco[(database banco)]
        dbnotif[(database notificacao)]
    end

    subgraph rabbit["RabbitMQ 3.13"]
        ex{{banco.eventos<br/>topic}}
        qnotif[[notificacao.transacao-concluida]]
        qcateg[[categorizacao.transacao-concluida]]
        dlx{{banco.eventos.dlx<br/>direct}}
        dlqnotif[[notificacao...dlq]]
        dlqcateg[[categorizacao...dlq]]
    end

    subgraph worker["notificacao-worker (porta 8081)"]
        listener[Listener de notificação<br/>idempotente, retry 1s/2s/4s]
    end

    mailpit[Mailpit<br/>SMTP 1025 / web 8025]
    anthropic[Anthropic<br/>claude-haiku-4-5<br/>opcional]

    cliente -->|HTTPS + Bearer| rest
    rest --> servicos
    servicos -->|mesma transação| dbbanco
    servicos -->|mesma transação| outbox
    outbox -.->|tabela no| dbbanco
    publisher -->|lê pendentes<br/>FOR UPDATE SKIP LOCKED| outbox
    publisher -->|transacao.concluida| ex
    ex --> qnotif
    ex --> qcateg
    qnotif --> listener
    qcateg --> categ
    qnotif -. rejeitada após 4 tentativas .-> dlx
    qcateg -. rejeitada após 4 tentativas .-> dlx
    dlx --> dlqnotif
    dlx --> dlqcateg
    listener --> dbnotif
    listener -->|e-mail texto puro| mailpit
    categ --> dbbanco
    categ -. nexo.ia.habilitada=true .-> anthropic
    resumo --> dbbanco
    resumo -. nexo.ia.habilitada=true .-> anthropic
```

## Responsabilidades

| Componente | O que faz |
|---|---|
| banco-api | Cadastro e login (JWT), contas, chaves Pix, depósito, saque, Pix, extrato, resumo mensal e administração. Grava cada operação concluída e o evento na outbox, na mesma transação. |
| OutboxPublisher | Publica os eventos pendentes da outbox no RabbitMQ e só os marca como publicados depois da confirmação do broker. |
| Consumer de categorização (banco-api) | Categoriza cada lançamento (regra por palavras-chave ou IA) sem sobrescrever a escolha do usuário. |
| notificacao-worker | Envia um e-mail por lançamento e grava a notificação. Ignora eventos já processados. |
| RabbitMQ | Exchange `banco.eventos` (topic) com uma fila por consumidor; mensagens que falham 4 vezes vão para a DLQ via `banco.eventos.dlx`. |
| PostgreSQL | Databases `banco` (API) e `notificacao` (worker), cada um com o seu Flyway. |
| Mailpit | Captura os e-mails em ambiente local. |
