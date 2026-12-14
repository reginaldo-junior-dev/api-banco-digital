# Nexo Bank

## Demonstração pública

**Swagger:** https://nexo-banco-api.onrender.com/swagger-ui.html

| Usuário | E-mail | Senha | Saldo inicial |
|---|---|---|---|
| Ana Demo | `ana@demo.nexobank.dev` | `demo12345` | R$ 5.000,00 |
| Bruno Demo | `bruno@demo.nexobank.dev` | `demo12345` | R$ 1.000,00 |

**Roteiro de teste (5 passos):**

1. **Login com a Ana:** `POST /api/v1/auth/login` com `{ "email": "ana@demo.nexobank.dev", "senha": "demo12345" }` e copie o `token`.
2. **Authorize:** clique no botão **Authorize** e cole o token (sem a palavra "Bearer").
3. **Consulte a chave do Bruno:** `GET /api/v1/chaves-pix/consulta/bruno@demo.nexobank.dev`.
4. **Pix de R$ 50:** `POST /api/v1/transferencias/pix` com um UUID qualquer no campo `Idempotency-Key` e `{ "chaveDestino": "bruno@demo.nexobank.dev", "valor": 50.00, "descricao": "Almoço" }`.
5. **Veja o extrato:** `GET /api/v1/contas/me/extrato` (em até 1 minuto o Pix aparece com a categoria `ALIMENTACAO`).

> Hospedado em plano gratuito: a primeira requisição pode levar até 1 minuto enquanto o servidor acorda. Na demonstração, a IA e o envio de e-mails estão desativados. Para ver tudo funcionando, rode localmente com Docker.

Os saldos da Ana e do Bruno voltam aos valores iniciais todo dia às 04:00 (horário de Brasília). Como o deploy foi feito: [`docs/DEPLOY.md`](docs/DEPLOY.md).

---

API REST de um banco digital simulado. O usuário se cadastra, recebe uma conta, faz depósitos e saques simulados, cadastra chaves Pix, transfere via Pix e consulta o extrato e um resumo mensal. Cada transação gera um evento no RabbitMQ:

- um serviço separado (**notificacao-worker**) envia um e-mail para cada lado da operação;
- a própria API **categoriza o lançamento** (por palavras-chave ou com IA, via Spring AI + Anthropic).

O foco do projeto é mostrar, de forma prática: **controle de concorrência em operações financeiras**, **idempotência**, **mensageria confiável** (transactional outbox, retry e DLQ), **integração com IA** com fallback e **testes de integração com Testcontainers**.

Não há front-end: a API é usada pelo Swagger UI.

## Tecnologias

| | |
|---|---|
| Linguagem | Java 21 |
| Framework | Spring Boot 4.2.0 (Web MVC, Validation, Security, Data JPA, AMQP, Mail, Actuator) |
| IA | Spring AI 2.1.0 com Anthropic (`claude-haiku-4-5`) |
| Banco | PostgreSQL 16 + Flyway |
| Mensageria | RabbitMQ 3.13 |
| Autenticação | JWT HS256 (`com.auth0:java-jwt`) + BCrypt |
| Documentação | springdoc-openapi (Swagger UI) |
| Testes | JUnit 5, Mockito, MockMvc, Testcontainers (PostgreSQL e RabbitMQ), Awaitility |
| Infra local | Docker Compose + Mailpit |
| CI | GitHub Actions (`./mvnw verify` nos dois serviços) |

## Arquitetura

![Arquitetura do Nexo Bank](docs/diagramas/arquitetura.jpeg)

### Do Pix ao e-mail

![Sequência do Pix até o e-mail](docs/diagramas/sequencia-pix.png)

## Como rodar do zero

**Pré-requisito:** Docker (com Docker Compose). Não é preciso ter Java instalado para subir o projeto.

1. Clone o repositório e entre na pasta:
   ```bash
   git clone https://github.com/reginaldo-junior-dev/api-banco-digital.git
   cd api-banco-digital
   ```

2. Crie o arquivo de variáveis a partir do exemplo:
   ```bash
   cp .env.example .env
   ```
   | Variável | Para que serve |
   |---|---|
   | `POSTGRES_USER` / `POSTGRES_PASSWORD` | Usuário e senha do PostgreSQL |
   | `RABBITMQ_USER` / `RABBITMQ_PASSWORD` | Usuário e senha do RabbitMQ (também usados no painel web) |
   | `JWT_SECRET` | Segredo do token. **Mínimo de 32 caracteres**, senão a API não sobe |
   | `ADMIN_EMAIL` / `ADMIN_SENHA` | Administrador criado na inicialização (obrigatórios) |
   | `NEXO_IA_HABILITADA` | `false` (padrão): categorização por palavras-chave. `true`: usa IA |
   | `ANTHROPIC_API_KEY` | Obrigatória só com `NEXO_IA_HABILITADA=true` |

   Os valores do exemplo funcionam para rodar localmente.

3. Suba tudo:
   ```bash
   docker compose up --build
   ```
   A primeira vez demora alguns minutos (download das imagens e build).

4. Pronto:

   | Serviço | Endereço |
   |---|---|
   | Swagger UI | http://localhost:8080/swagger-ui.html |
   | Mailpit (e-mails) | http://localhost:8025 |
   | RabbitMQ (painel) | http://localhost:15672 (usuário e senha do `.env`) |
   | Health da API | http://localhost:8080/actuator/health |
   | Health do worker | http://localhost:8081/actuator/health |

Para parar: `docker compose down`. Para apagar também os dados: `docker compose down -v`.

## Testando o fluxo pelo Swagger

Abra http://localhost:8080/swagger-ui.html. Os campos já vêm com exemplos preenchidos.

1. **Cadastre dois clientes** em `POST /api/v1/auth/cadastro` (o CPF precisa ser válido; use, por exemplo, um gerador de CPF):
   ```json
   { "nome": "Ana Maria da Silva", "cpf": "529.982.247-25", "email": "ana@teste.com", "senha": "senha1234" }
   ```
   ```json
   { "nome": "Bruno Costa Lima", "cpf": "<outro CPF válido>", "email": "bruno@teste.com", "senha": "senha1234" }
   ```
2. **Login do Bruno** em `POST /api/v1/auth/login`, copie o `token`, clique em **Authorize** e cole só o token (sem "Bearer").
3. **Chave Pix do Bruno:** `POST /api/v1/chaves-pix` com `{ "tipo": "EMAIL" }`.
4. **Troque para a Ana:** Authorize → Logout → login da Ana → Authorize com o token dela.
5. **Depósito:** `POST /api/v1/depositos` com `{ "valor": 500.00 }` e um UUID no campo `Idempotency-Key`. Repita com a mesma chave: a resposta é a mesma e nada é executado de novo.
6. **Consulte a chave:** `GET /api/v1/chaves-pix/consulta/bruno@teste.com` (dados mascarados).
7. **Pix:** `POST /api/v1/transferencias/pix` com **outro** UUID no `Idempotency-Key`:
   ```json
   { "chaveDestino": "bruno@teste.com", "valor": 50.00, "descricao": "Almoço no restaurante" }
   ```
8. **Extrato:** `GET /api/v1/contas/me/extrato`. Em alguns segundos o Pix aparece com categoria `ALIMENTACAO`.
9. **Resumo do mês:** `GET /api/v1/contas/me/resumo`.
10. **E-mails:** abra http://localhost:8025. Chegam "Depósito de R$ 500,00 recebido", "Pix de R$ 50,00 enviado" (Ana) e "Você recebeu um Pix de R$ 50,00" (Bruno).

**Administração:** faça login com `ADMIN_EMAIL` / `ADMIN_SENHA` do `.env`, use `GET /api/v1/admin/contas` para listar as contas e `PATCH /api/v1/admin/contas/{id}/bloqueio` com `{ "bloqueada": true, "motivo": "Suspeita de fraude" }`. Um Pix para essa conta passa a dar 422 `CONTA_DESTINO_INDISPONIVEL`.

**Erros para experimentar:** Pix de R$ 6.000,00 (`LIMITE_POR_OPERACAO_EXCEDIDO`), Pix para a própria chave (`TRANSFERENCIA_PARA_PROPRIA_CONTA`), mesma `Idempotency-Key` com outro valor (`IDEMPOTENCY_KEY_REUTILIZADA`). Todos os erros seguem o formato ProblemDetail (RFC 7807) com a propriedade `codigo`.

## Ligando a IA

Por padrão a categorização é feita por palavras-chave e o resumo usa um texto padrão. Para usar a IA:

1. Crie uma chave em https://console.anthropic.com (menu API Keys).
2. No `.env`: `NEXO_IA_HABILITADA=true` e `ANTHROPIC_API_KEY=<sua chave>`.
3. `docker compose up -d --force-recreate banco-api`.

Um Pix com a descrição "Almoço no restaurante" passa a ser categorizado como `ALIMENTACAO` com origem `IA`, e o resumo mensal ganha uma análise escrita pela IA. Se a IA falhar ou demorar mais de 10 segundos, a API volta automaticamente para a categorização por palavras-chave. O `.env` não é versionado: a chave nunca vai para o repositório.

## Decisões técnicas

- **Lock pessimista em ordem de id.** Toda operação que altera saldo trava as contas com `SELECT ... FOR UPDATE` e só então lê saldo, status e limites. No Pix, as duas contas são travadas sempre em ordem crescente de id, independentemente de quem é origem ou destino. Assim, A→B e B→A simultâneos esperam um pelo outro em vez de entrar em deadlock.
- **Idempotência.** Depósito, saque e Pix exigem `Idempotency-Key`. A chave é gravada junto com a resposta, na mesma transação da operação. Requisições simultâneas com a mesma chave são serializadas por um lock consultivo do PostgreSQL (`pg_advisory_xact_lock`): a primeira executa e as demais recebem exatamente a mesma resposta.
- **Transactional outbox.** A operação e o evento são gravados na mesma transação; um publisher separado envia os eventos ao RabbitMQ com publisher confirms. Nenhum evento é perdido nem inventado se a aplicação cair no meio do caminho.
- **Retry e DLQ.** Cada consumidor tenta processar a mensagem 4 vezes (esperando 1s, 2s e 4s). Depois disso, a mensagem vai para a DLQ da fila, sem travar as demais.
- **Consumidores idempotentes.** A entrega é "pelo menos uma vez"; a tabela `evento_processado` garante que cada evento produza efeito uma única vez.
- **Categorização com fallback.** A interface `CategorizadorTransacao` tem duas implementações (IA e regra). A IA recebe só a descrição e o valor; erro ou timeout cai na regra. A categoria escolhida pelo usuário nunca é sobrescrita.
- **Resumo com cache.** Os totais vêm sempre do SQL; só a análise em texto fica em cache e é gerada de novo quando algum lançamento do mês muda. A IA recebe apenas totais, nunca nomes, CPF ou descrições.
- **Relógio injetável.** Toda regra de horário (limite noturno, limite diário, expiração do token) usa um `Clock` injetado, o que permite testar esses limites com o horário fixado.

A especificação completa e o registro de decisões estão em [`docs/ESPECIFICACAO.md`](docs/ESPECIFICACAO.md).

## Testes

Os testes de integração sobem PostgreSQL e RabbitMQ reais com Testcontainers, então precisam do Docker rodando (e do Java 21):

```bash
cd banco-api && ./mvnw verify
cd notificacao-worker && ./mvnw verify
```

Destaques: 10 Pix simultâneos com saldo para 5 (exatamente 5 sucessos), Pix cruzados A→B e B→A em paralelo sem deadlock, 5 requisições simultâneas com a mesma `Idempotency-Key`, RabbitMQ pausado durante a publicação da outbox e mensagem inválida indo para a DLQ. Nenhum teste chama a API da Anthropic.

## Estrutura do repositório

```
api-banco-digital/
├── render.yaml               Blueprint da demonstração pública na Render
├── compose.yaml              infraestrutura local (PostgreSQL, RabbitMQ, Mailpit e os 2 serviços)
├── .env.example              variáveis de ambiente (copie para .env)
├── docs/
│   ├── ESPECIFICACAO.md      especificação e registro de decisões
│   ├── DEPLOY.md             passo a passo do deploy (Render, Neon, CloudAMQP)
│   └── diagramas/            arquitetura e sequência do Pix (imagens)
├── banco-api/                API REST (porta 8080)
│   └── src/main/java/br/com/nexobank/api/
│       ├── config/           Security, RabbitMQ, OpenAPI, IA, Clock
│       ├── shared/           exception, idempotencia, outbox, util
│       ├── auth/  usuario/  conta/  chavepix/  transacao/
│       ├── categorizacao/  resumo/  admin/
└── notificacao-worker/       consumidor de notificações (porta 8081)
    └── src/main/java/br/com/nexobank/worker/
        ├── config/
        └── notificacao/
```

Dentro de cada funcionalidade, as classes ficam em subpacotes por tipo: `controller`, `service`, `repository`, `model`, `dto` e `exception`.
