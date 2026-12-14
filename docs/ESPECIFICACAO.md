# Nexo Bank – Especificação do Projeto

> Documento fechado. Tudo o que o projeto faz está descrito aqui. O que não está aqui **não deve ser feito**.
> Qualquer mudança neste documento é decidida pelo Reginaldo, nunca pelo Claude Code.

---

## 1. Visão geral

API REST de um banco digital simulado. O usuário se cadastra, recebe uma conta, faz depósitos e saques simulados, cadastra chaves Pix, transfere dinheiro via Pix e consulta o extrato. Cada transação gera um evento publicado no RabbitMQ:
- um serviço separado (**notificacao-worker**) consome o evento e envia e-mails, capturados pelo Mailpit;
- a própria API consome o evento para **categorizar a transação com IA**, usando o Spring AI.

O usuário também consulta um **resumo mensal** com gastos por categoria e uma análise em texto gerada por IA.

**Objetivo do projeto (portfólio):** demonstrar controle de concorrência em operações financeiras, idempotência, mensageria assíncrona com RabbitMQ (incluindo outbox, retry e DLQ), integração com IA usando o Spring AI e testes de integração com Testcontainers.

**Não existe front-end.** A API é usada pelo Swagger UI, localmente e numa versão pública de demonstração (Fase 7).

---

## 2. Stack (fixa)

| Item | Escolha |
|---|---|
| Linguagem | Java 21 |
| Framework | Spring Boot 4.x + Spring AI 2.x (ver regra de versão abaixo) |
| Módulos Spring | Web, Validation, Security, Data JPA, AMQP, Mail (só no worker), Actuator |
| Banco | PostgreSQL 16 |
| Migrations | Flyway |
| Mensageria | RabbitMQ 3.13 com management plugin |
| E-mail (dev) | Mailpit (SMTP 1025, interface web 8025) |
| Autenticação | JWT HS256 (biblioteca `com.auth0:java-jwt`) + BCrypt |
| IA | Spring AI com o provedor **Anthropic**, modelo `claude-haiku-4-5` |
| Documentação | springdoc-openapi (Swagger UI) |
| Testes | JUnit 5, Mockito, MockMvc, Testcontainers (PostgreSQL e RabbitMQ) |
| Build | Maven (com Maven Wrapper) |
| Infra local | Docker (Dockerfile multi-stage em cada serviço) + Docker Compose |
| CI | GitHub Actions rodando `./mvnw verify` nos dois serviços |
| Boilerplate | Lombok **somente** nas entidades JPA (`@Getter`, `@Setter`, `@NoArgsConstructor`). DTOs são `record`. Mapeamento DTO↔entidade é manual (sem MapStruct). |

**Regra de versão (decidida na Fase 0, uma única vez):** use a última versão estável do Spring Boot 4.x e a versão estável do Spring AI 2.x compatível com ela. Se o Spring AI 2.x ainda não tiver versão GA compatível, use Spring Boot 3.5.x + Spring AI 1.1.x. Registre a escolha na seção 15 (Registro de decisões). Depois disso, as versões não mudam.

**Bibliotecas proibidas** (não adicionar): Kafka, Redis, MapStruct, Thymeleaf, Feign, Resilience4j, Keycloak, H2, Swagger annotations além do springdoc, qualquer lib de front-end.

---

## 3. Estrutura do repositório

Repositório: `api-banco-digital`. São dois projetos Maven **independentes**, sem POM pai:

```
api-banco-digital/
├── CLAUDE.md
├── README.md
├── compose.yaml
├── .env.example
├── .github/workflows/ci.yml
├── docs/
│   ├── ESPECIFICACAO.md
│   └── diagramas/            (Fase 6)
├── banco-api/                (porta 8080)
│   ├── Dockerfile
│   ├── pom.xml
│   └── src/main/java/br/com/nexobank/api/
│       ├── NexoBankApiApplication.java
│       ├── config/           (Security, RabbitMQ, OpenAPI, Jackson, Clock, properties; sem subpacotes)
│       ├── shared/           (exception, idempotencia, outbox, util)
│       ├── usuario/
│       ├── auth/
│       ├── conta/
│       ├── chavepix/
│       ├── transacao/        (depósito, saque, Pix, lançamentos, extrato)
│       ├── categorizacao/    (consumer RabbitMQ + IA)
│       ├── resumo/
│       └── admin/
└── notificacao-worker/       (porta 8081, só actuator)
    ├── Dockerfile
    ├── pom.xml
    └── src/main/java/br/com/nexobank/worker/
        ├── NotificacaoWorkerApplication.java
        ├── config/
        └── notificacao/
```

Organização **por funcionalidade**. Dentro de cada pacote de funcionalidade, as classes ficam em **subpacotes por tipo**, criando só os que tiverem arquivos:

| Subpacote | Conteúdo |
|---|---|
| `controller` | controllers REST |
| `service` | regras de negócio (e componentes de inicialização da funcionalidade) |
| `repository` | repositórios Spring Data |
| `model` | entidades JPA e enums |
| `dto` | records de requisição e resposta |
| `exception` | exceções de negócio da funcionalidade |

Classes compartilhadas ficam em `shared/`, também com subpacotes:
- `shared/exception`: exceção base de negócio, handler global (`ProblemDetail`) e catálogo de códigos;
- `shared/idempotencia`;
- `shared/outbox`;
- `shared/util`: utilitários e validadores reutilizáveis.

`config/` fica **sem subpacotes**: configurações, classes `@ConfigurationProperties` e o filtro JWT do Spring Security.

Exemplo:
```
usuario/
├── model/        Usuario, Perfil
├── repository/   UsuarioRepository
├── service/      UsuarioService, AdminInicializador
└── exception/    EmailJaCadastradoException, CpfJaCadastradoException
```

**Idioma:** nomes de domínio em português (`Conta`, `Transacao`, `saldo`), sufixos técnicos em inglês (`ContaController`, `ContaService`, `ContaRepository`). Mensagens de erro em português.

---

## 4. Regras gerais

- **Dinheiro:** `BigDecimal`, coluna `numeric(15,2)`. Valor deve ser maior que zero e ter no máximo 2 casas decimais. Mais de 2 casas → 400 `DADOS_INVALIDOS` (não arredonda).
- **Datas:** gravadas como `timestamptz` em UTC (`OffsetDateTime`). Respostas em ISO-8601 UTC. Regras de horário (limite noturno, dia do limite diário) usam o fuso **America/Sao_Paulo**.
- **Relógio:** injetar um `java.time.Clock` (bean) em todo lugar que usar a hora atual, para os testes conseguirem fixar o horário.
- **IDs:** UUID em todas as tabelas, gerados pela aplicação.
- **Paginação:** parâmetros `page` (padrão 0) e `size` (padrão 20, máximo 100). Resposta com `conteudo`, `pagina`, `tamanho`, `totalElementos`, `totalPaginas`.
- **Erros:** sempre no formato `ProblemDetail` (RFC 7807) com a propriedade extra `codigo` (seção 10).
- **Logs:** nunca logar senha, token, CPF completo nem a chave da API de IA.

---

## 5. Modelo de dados (banco-api, database `banco`)

### usuario
| coluna | tipo | regra |
|---|---|---|
| id | uuid PK | |
| nome | varchar(120) | obrigatório |
| cpf | char(11) | único, só dígitos, validado pelos dígitos verificadores |
| email | varchar(160) | único, gravado em minúsculas |
| senha_hash | varchar(100) | BCrypt |
| perfil | varchar(10) | `CLIENTE` ou `ADMIN` |
| criado_em | timestamptz | |

### conta
| coluna | tipo | regra |
|---|---|---|
| id | uuid PK | |
| usuario_id | uuid FK único | 1 conta por cliente |
| agencia | char(4) | sempre `0001` |
| numero | char(8) | único, 8 dígitos aleatórios |
| saldo | numeric(15,2) | nunca negativo (constraint `CHECK (saldo >= 0)`) |
| status | varchar(12) | `ATIVA` ou `BLOQUEADA` |
| motivo_bloqueio | varchar(200) | nulo quando ativa |
| criada_em | timestamptz | |

### chave_pix
| coluna | tipo | regra |
|---|---|---|
| id | uuid PK | |
| conta_id | uuid FK | |
| tipo | varchar(10) | `CPF`, `EMAIL`, `TELEFONE`, `ALEATORIA` |
| valor | varchar(160) | único no sistema todo |
| criada_em | timestamptz | |

### transacao
| coluna | tipo | regra |
|---|---|---|
| id | uuid PK | |
| natureza | varchar(10) | `DEPOSITO`, `SAQUE`, `PIX` |
| valor | numeric(15,2) | |
| descricao | varchar(140) | opcional |
| conta_origem_id | uuid FK | nulo em DEPOSITO |
| conta_destino_id | uuid FK | nulo em SAQUE |
| criada_em | timestamptz | |

### lancamento (linha do extrato)
| coluna | tipo | regra |
|---|---|---|
| id | uuid PK | |
| transacao_id | uuid FK | |
| conta_id | uuid FK | |
| tipo | varchar(7) | `CREDITO` ou `DEBITO` |
| tipo_movimento | varchar(12) | `DEPOSITO`, `SAQUE`, `PIX_ENVIADO`, `PIX_RECEBIDO` |
| valor | numeric(15,2) | sempre positivo |
| saldo_apos | numeric(15,2) | saldo da conta logo após o lançamento |
| categoria | varchar(25) | nulo até ser categorizado (seção 8) |
| categoria_origem | varchar(10) | `IA`, `REGRA`, `USUARIO`; nulo até categorizar |
| criado_em | timestamptz | |
| atualizado_em | timestamptz | muda quando a categoria muda |

Índice: `(conta_id, criado_em DESC)`.

Um depósito gera 1 lançamento CREDITO, um saque gera 1 DEBITO, e um Pix gera 2: DEBITO na origem e CREDITO no destino.

### chave_idempotencia
| coluna | tipo |
|---|---|
| chave | uuid |
| usuario_id | uuid |
| hash_requisicao | char(64) (SHA-256 de método + caminho + corpo) |
| status_http | int |
| corpo_resposta | jsonb |
| criada_em | timestamptz |

PK: `(chave, usuario_id)`.

### outbox_evento
| coluna | tipo |
|---|---|
| id | uuid PK (é o `eventoId` do evento) |
| tipo | varchar(40) |
| routing_key | varchar(60) |
| payload | jsonb |
| criado_em | timestamptz |
| publicado_em | timestamptz (nulo até publicar) |
| tentativas | int (padrão 0) |

Índice parcial: `WHERE publicado_em IS NULL`.

### evento_processado (idempotência do consumer de categorização)
| coluna | tipo |
|---|---|
| evento_id | uuid |
| consumidor | varchar(40) |
| processado_em | timestamptz |

PK: `(evento_id, consumidor)`.

### resumo_mensal
| coluna | tipo |
|---|---|
| id | uuid PK |
| conta_id | uuid |
| mes | char(7) (`AAAA-MM`) |
| analise | text |
| gerada_por_ia | boolean |
| gerado_em | timestamptz |

Único: `(conta_id, mes)`.

---

## 6. Endpoints (banco-api)

Todos com prefixo `/api/v1`. "Autenticado" significa um header `Authorization: Bearer <token>` válido.

### 6.1 Autenticação e cadastro (públicos)

**POST `/auth/cadastro`** → 201
```json
{ "nome": "...", "cpf": "12345678909", "email": "...", "senha": "..." }
```
- Senha: mínimo 8 caracteres, com pelo menos 1 letra e 1 número, e no máximo 72 bytes em UTF-8 (limite do BCrypt). Acima disso → 400 `DADOS_INVALIDOS` com a mensagem "A senha deve ter no máximo 72 caracteres".
- CPF aceita com ou sem máscara. É normalizado para só dígitos e validado.
- Cria o usuário com perfil `CLIENTE` e a conta `ATIVA` com saldo 0, **na mesma transação**.
- Resposta: `{ usuarioId, nome, email, conta: { agencia, numero } }`.
- Erros: `EMAIL_JA_CADASTRADO` e `CPF_JA_CADASTRADO` (409).

**POST `/auth/login`** → 200
```json
{ "email": "...", "senha": "..." }
```
- Resposta: `{ "token": "...", "tipo": "Bearer", "expiraEm": "..." }`.
- O token expira em **60 minutos**. Claims: `sub` = usuarioId e `perfil`.
- Erro genérico `CREDENCIAIS_INVALIDAS` (401), sem dizer se o e-mail existe.
- **Não existe** refresh token nem logout. O cliente descarta o token.

### 6.2 Conta (autenticado, perfil CLIENTE)

**GET `/contas/me`** → `{ id, agencia, numero, saldo, status, titular: nome }`

### 6.3 Chaves Pix (autenticado, CLIENTE)

**POST `/chaves-pix`** → 201 `{ id, tipo, valor, criadaEm }`
```json
{ "tipo": "EMAIL" }                            // CPF, EMAIL, ALEATORIA: sem valor
{ "tipo": "TELEFONE", "valor": "+5521999998888" }
```
- `CPF`: usa o CPF do próprio usuário.
- `EMAIL`: usa o e-mail do próprio usuário.
- `TELEFONE`: valor obrigatório no formato `+55` + DDD + 8 ou 9 dígitos.
- `ALEATORIA`: o sistema gera um UUID.
- No máximo **5 chaves por conta**. Na sexta → 422 `LIMITE_CHAVES_ATINGIDO`.
- Chave já cadastrada (por qualquer pessoa) → 409 `CHAVE_PIX_JA_CADASTRADA`.

**GET `/chaves-pix`** → lista das chaves do usuário.

**DELETE `/chaves-pix/{id}`** → 204. A chave precisa ser do usuário. Se não for → 404.

**GET `/chaves-pix/consulta/{valor}`** → dados para confirmar antes de transferir:
```json
{ "titular": "Reginaldo J. W. S.", "documento": "***.456.789-**", "agencia": "0001", "conta": "****5678" }
```
- Máscara do nome: primeiro nome completo + iniciais dos demais com ponto.
- Chave inexistente → 404 `CHAVE_PIX_NAO_ENCONTRADA`.

### 6.4 Operações (autenticado, CLIENTE, **header `Idempotency-Key` obrigatório**)

**POST `/depositos`** → 201 `TransacaoResponse`
```json
{ "valor": 150.00, "descricao": "opcional" }
```
- Depósito simulado na própria conta. Máximo **R$ 50.000,00** por operação → senão 422 `LIMITE_POR_OPERACAO_EXCEDIDO`.
- Conta bloqueada → 422 `CONTA_BLOQUEADA`.

**POST `/saques`** → 201 `TransacaoResponse`
```json
{ "valor": 100.00 }
```
- Máximo **R$ 2.000,00** por operação.
- Exige saldo suficiente (`SALDO_INSUFICIENTE`) e conta ativa (`CONTA_BLOQUEADA`).

**POST `/transferencias/pix`** → 201 `TransacaoResponse`
```json
{ "chaveDestino": "fulano@email.com", "valor": 50.00, "descricao": "Almoço" }
```
Regras, validadas **nesta ordem** (a primeira que falhar define o erro):
1. A chave existe, senão 404 `CHAVE_PIX_NAO_ENCONTRADA`.
2. O destino não é a própria conta, senão 422 `TRANSFERENCIA_PARA_PROPRIA_CONTA`.
3. Limite por operação: R$ 5.000,00, senão 422 `LIMITE_POR_OPERACAO_EXCEDIDO`.
4. Limite noturno: das **20:00 às 05:59** (horário de São Paulo), máximo R$ 1.000,00 por operação, senão 422 `LIMITE_NOTURNO_EXCEDIDO`.
5. *(trava as duas contas – seção 7.1)*
6. A conta de origem está ativa, senão 422 `CONTA_BLOQUEADA`.
7. A conta de destino está ativa, senão 422 `CONTA_DESTINO_INDISPONIVEL`.
8. Limite diário: a soma dos Pix **enviados** no dia civil de São Paulo, mais este, não pode passar de R$ 10.000,00, senão 422 `LIMITE_DIARIO_EXCEDIDO`.
9. Saldo suficiente, senão 422 `SALDO_INSUFICIENTE`.

`TransacaoResponse`:
```json
{
  "id": "uuid", "natureza": "PIX", "valor": 50.00, "descricao": "Almoço",
  "origem":  { "titular": "Reginaldo J. W. S.", "agencia": "0001", "conta": "****1234" },
  "destino": { "titular": "Fulano B.",          "agencia": "0001", "conta": "****5678" },
  "saldoAtual": 950.00,
  "criadaEm": "2026-12-14T15:00:00Z"
}
```
Em depósito, `origem` vem nulo. Em saque, `destino` vem nulo. `saldoAtual` é o saldo da conta de quem fez a operação.

### 6.5 Extrato e resumo (autenticado, CLIENTE)

**GET `/contas/me/extrato?inicio=2026-12-01&fim=2026-12-31&page=0&size=20`**
- Padrão: os últimos 30 dias. Intervalo máximo de 90 dias, senão 400 `DADOS_INVALIDOS`. `inicio` e `fim` são datas (sem hora) no fuso de São Paulo, inclusivas.
- Ordem: mais recente primeiro.
- Item: `{ id, transacaoId, tipo, tipoMovimento, valor, saldoApos, descricao, contraparte (nome mascarado ou null), categoria, categoriaOrigem, criadoEm }`.

**PATCH `/contas/me/extrato/{lancamentoId}/categoria`** → 200 com o item atualizado
```json
{ "categoria": "ALIMENTACAO" }
```
- Só para lançamentos `DEBITO` da própria conta. Grava `categoria_origem = USUARIO` e atualiza `atualizado_em`.
- Lançamento CREDITO → 422 `CATEGORIA_NAO_EDITAVEL`.

**GET `/contas/me/resumo?mes=2026-12`** → (detalhes na seção 8.3)
```json
{
  "mes": "2026-12",
  "totalEntradas": 3000.00,
  "totalSaidas": 1250.00,
  "saidasPorCategoria": [ { "categoria": "ALIMENTACAO", "total": 500.00, "percentual": 40.0 } ],
  "naoCategorizado": 0.00,
  "analise": "texto...",
  "analiseGeradaPorIa": true
}
```

### 6.6 Administração (autenticado, perfil ADMIN)

**GET `/admin/contas?status=BLOQUEADA&page=0&size=20`** → contas com `{ id, agencia, numero, titular (nome completo), email, saldo, status, motivoBloqueio }`.

**PATCH `/admin/contas/{id}/bloqueio`** → 200
```json
{ "bloqueada": true, "motivo": "Suspeita de fraude" }
```
- O motivo é obrigatório quando `bloqueada = true`. Ao desbloquear, o motivo é limpo.
- Conta bloqueada não envia Pix, não saca, não deposita e não recebe Pix.

O admin é criado na inicialização a partir das variáveis `ADMIN_EMAIL` e `ADMIN_SENHA`, só se ainda não existir, e **não tem conta**. Não existe endpoint para criar ou promover admin.

### 6.7 Públicos técnicos
`/swagger-ui.html`, `/v3/api-docs/**`, `/actuator/health`.

---

## 7. Regras técnicas críticas

### 7.1 Concorrência (lock pessimista)
- Toda operação que altera saldo busca as contas envolvidas com `SELECT ... FOR UPDATE` (`@Lock(PESSIMISTIC_WRITE)`) **dentro da mesma transação**.
- No Pix, as duas contas são travadas **em ordem crescente de `id`**, independentemente de quem é origem ou destino. Isso evita deadlock.
- Saldo, limite diário e status são lidos **depois** do lock.

### 7.2 Idempotência
- `Idempotency-Key` é obrigatório em `/depositos`, `/saques` e `/transferencias/pix`. Precisa ser um UUID válido. Se faltar ou for inválido → 400 `IDEMPOTENCY_KEY_INVALIDA`.
- Fluxo:
  1. Procura `(chave, usuarioId)`.
  2. Se existir com o mesmo `hash_requisicao`, devolve o `status_http` e o `corpo_resposta` gravados, **sem executar nada**.
  3. Se existir com hash diferente → 422 `IDEMPOTENCY_KEY_REUTILIZADA`.
  4. Se não existir, executa a operação e grava a chave **na mesma transação** da operação. Grava apenas respostas de sucesso (2xx). Erros não são gravados, então o cliente pode tentar de novo com a mesma chave.
- Requisições simultâneas com a mesma chave: no início da transação, **antes de consultar a chave**, a aplicação pega um lock consultivo do Postgres (`pg_advisory_xact_lock`) para (usuário + chave). As requisições com a mesma chave ficam em fila: a primeira executa e grava, e as seguintes encontram a chave e devolvem **exatamente a mesma resposta** (mesmo status e mesmo corpo), sem executar nada. O lock é liberado automaticamente no commit ou rollback.
- Rede de segurança: se, mesmo assim, a gravação falhar na PK, a transação (incluindo a operação) é desfeita, e a chave é relida para devolver a resposta gravada.
- Chaves com mais de 24h são apagadas por um job `@Scheduled` que roda a cada 1 hora.

### 7.3 Transactional Outbox
- Toda operação concluída (depósito, saque ou Pix) grava **um** registro em `outbox_evento` na **mesma transação** da operação. A aplicação **nunca** publica no RabbitMQ dentro da transação de negócio.
- `OutboxPublisher`: `@Scheduled(fixedDelay = 2000)`. Busca até 50 eventos não publicados, em ordem de `criado_em`, com `FOR UPDATE SKIP LOCKED`, publica cada um com publisher confirms e marca `publicado_em`. Se falhar, incrementa `tentativas` e tenta de novo no próximo ciclo.

---

## 8. Mensageria e IA

### 8.1 Topologia RabbitMQ (declarada pela banco-api, re-declarada pelo worker)
- Exchange `banco.eventos` (topic, durável).
- Exchange de dead letter `banco.eventos.dlx` (direct, durável).
- Fila `notificacao.transacao-concluida` (durável). Binding `transacao.concluida`. DLQ `notificacao.transacao-concluida.dlq`.
- Fila `categorizacao.transacao-concluida` (durável). Binding `transacao.concluida`. DLQ `categorizacao.transacao-concluida.dlq`.
- Retry nos consumers: 3 tentativas com backoff de 1s, 2s e 4s. Depois disso, a mensagem é rejeitada sem requeue e vai para a DLQ.
- Mensagens em JSON (`Jackson2JsonMessageConverter`).

### 8.2 Evento `TRANSACAO_CONCLUIDA` (routing key `transacao.concluida`)
```json
{
  "eventoId": "uuid", "tipo": "TRANSACAO_CONCLUIDA", "ocorridoEm": "2026-12-14T15:00:00Z",
  "transacaoId": "uuid", "natureza": "PIX", "valor": 50.00, "descricao": "Almoço",
  "lancamentos": [
    { "lancamentoId": "uuid", "contaId": "uuid", "tipo": "DEBITO",  "tipoMovimento": "PIX_ENVIADO",
      "titularNome": "Reginaldo Junior...", "titularEmail": "r@x.com", "saldoApos": 950.00 },
    { "lancamentoId": "uuid", "contaId": "uuid", "tipo": "CREDITO", "tipoMovimento": "PIX_RECEBIDO",
      "titularNome": "Fulano...", "titularEmail": "f@x.com", "saldoApos": 50.00 }
  ]
}
```
Cada serviço tem sua **própria cópia** do `record` do evento. Não existe módulo compartilhado.

### 8.3 Categorização com IA (consumer dentro da banco-api)
Consome `categorizacao.transacao-concluida`. Idempotente via `evento_processado` (consumidor `categorizacao`). Para cada lançamento do evento:

| Caso | Categoria | Origem |
|---|---|---|
| CREDITO (depósito, Pix recebido) | `RECEITA` | REGRA |
| SAQUE | `SAQUE` | REGRA |
| PIX_ENVIADO sem descrição | `OUTROS` | REGRA |
| PIX_ENVIADO com descrição | resultado do `CategorizadorTransacao` | IA ou REGRA |

Se o lançamento já tiver `categoria_origem = USUARIO`, não altera.

**Categorias (enum `Categoria`):** `ALIMENTACAO`, `TRANSPORTE`, `MORADIA`, `CONTAS`, `SAUDE`, `EDUCACAO`, `LAZER`, `COMPRAS`, `TRANSFERENCIA_PESSOAL`, `OUTROS`, `RECEITA`, `SAQUE`. O usuário e a IA só podem atribuir as 10 primeiras.

**Interface `CategorizadorTransacao`**, com duas implementações:
- `CategorizadorIa` (Spring AI `ChatClient`): envia a descrição e o valor e pede **uma única palavra** entre as 10 categorias. Se a resposta não for uma categoria válida, usa `OUTROS`. Se der erro ou timeout (10s), cai no `CategorizadorPorRegra`.
- `CategorizadorPorRegra`: mapa fixo de palavras-chave (ex.: "almoço", "ifood", "mercado" → ALIMENTACAO; "uber", "gasolina" → TRANSPORTE; "aluguel" → MORADIA; "luz", "internet" → CONTAS). O padrão é `OUTROS`. Mínimo de 5 palavras por categoria.
- A escolha é pela propriedade `nexo.ia.habilitada` (padrão `false`). Com `true`, a variável `ANTHROPIC_API_KEY` é obrigatória.

Prompt do categorizador (fixo, em `src/main/resources/prompts/categorizar.st`):
```
Você classifica transações bancárias brasileiras.
Responda com UMA palavra, exatamente uma destas: ALIMENTACAO, TRANSPORTE, MORADIA, CONTAS, SAUDE, EDUCACAO, LAZER, COMPRAS, TRANSFERENCIA_PESSOAL, OUTROS.
Descrição: {descricao}
Valor: R$ {valor}
```

### 8.4 Resumo mensal
- Totais calculados com SQL (soma por tipo e por categoria) do mês no fuso de São Paulo. `naoCategorizado` = soma dos DEBITO com categoria nula.
- `percentual` = total da categoria ÷ `totalSaidas` × 100, com 1 casa decimal.
- **Análise em texto:**
  - Se existir `resumo_mensal` para (conta, mês) com `gerado_em` maior que o `max(atualizado_em)` dos lançamentos do mês, reutiliza.
  - Senão, gera de novo e salva (upsert).
  - Com IA habilitada: o `ChatClient` recebe só os totais (nunca nomes, CPF ou descrições). O prompt fica em `prompts/resumo.st` e pede no máximo 600 caracteres, em português, com tom neutro, sem conselhos de investimento.
  - Sem IA ou em caso de erro: texto montado por template, por exemplo: "Em 12/2026 você recebeu R$ X e gastou R$ Y. Sua maior categoria de gasto foi Z (N%)." Nesse caso, `analiseGeradaPorIa = false`.
- Mês sem lançamentos: totais zerados e a análise "Não houve movimentações neste mês." (sem chamar a IA).
- Mês futuro → 400 `DADOS_INVALIDOS`.

### 8.5 notificacao-worker
- Consome `notificacao.transacao-concluida`.
- Database próprio: `notificacao`, no mesmo container Postgres, com Flyway próprio.
- Tabelas:
  - `notificacao (id, evento_id, lancamento_id, destinatario_email, assunto, corpo, enviada_em)`, com único em `(evento_id, lancamento_id)`;
  - `evento_processado`, igual à da banco-api.
- Para cada lançamento do evento, envia **1 e-mail em texto puro** via Spring Mail para o Mailpit e grava em `notificacao`:

| tipoMovimento | Assunto |
|---|---|
| DEPOSITO | "Depósito de R$ X recebido" |
| SAQUE | "Saque de R$ X realizado" |
| PIX_ENVIADO | "Pix de R$ X enviado" |
| PIX_RECEBIDO | "Você recebeu um Pix de R$ X" |

  O corpo tem valor, data/hora em São Paulo, descrição (se houver) e saldo após a operação.
- Idempotente: evento já processado é ignorado (ack sem enviar).
- Propriedade `nexo.notificacao.envio-email` (padrão `true`). Com `false`, o worker **só grava** a notificação na tabela e registra no log `Notificação registrada (envio de e-mail desativado)`, sem usar o Spring Mail. Na demonstração pública, fica `false` (seção 16).
- Sem endpoints além de `/actuator/health`.

---

## 9. Segurança
- Stateless, sem sessão, CSRF desabilitado (API só com Bearer token).
- `JWT_SECRET` com pelo menos 32 caracteres. Se for menor, a aplicação **não sobe**.
- O perfil é lido do token. Rotas `/admin/**` exigem ADMIN. As demais rotas autenticadas exigem CLIENTE.
- Um cliente nunca acessa conta, chave ou lançamento de outro. Tentativa → 404 (não 403, para não revelar que o recurso existe).
- Erros 401 e 403 também saem em `ProblemDetail`.
- Fora do escopo: rate limit, 2FA, recuperação de senha, OAuth.

---

## 10. Catálogo de erros

| HTTP | codigo | Quando |
|---|---|---|
| 400 | `DADOS_INVALIDOS` | Bean Validation, JSON malformado, parâmetros inválidos. Inclui a propriedade `campos: [{campo, mensagem}]` |
| 400 | `IDEMPOTENCY_KEY_INVALIDA` | header ausente ou não é UUID |
| 401 | `NAO_AUTENTICADO` | sem token, token inválido ou expirado |
| 401 | `CREDENCIAIS_INVALIDAS` | login falhou |
| 403 | `ACESSO_NEGADO` | perfil errado para a rota |
| 404 | `RECURSO_NAO_ENCONTRADO` | id inexistente ou de outro usuário |
| 404 | `CHAVE_PIX_NAO_ENCONTRADA` | |
| 409 | `EMAIL_JA_CADASTRADO` | |
| 409 | `CPF_JA_CADASTRADO` | |
| 409 | `CHAVE_PIX_JA_CADASTRADA` | |
| 422 | `LIMITE_CHAVES_ATINGIDO` | |
| 422 | `SALDO_INSUFICIENTE` | |
| 422 | `LIMITE_POR_OPERACAO_EXCEDIDO` | |
| 422 | `LIMITE_NOTURNO_EXCEDIDO` | |
| 422 | `LIMITE_DIARIO_EXCEDIDO` | |
| 422 | `CONTA_BLOQUEADA` | |
| 422 | `CONTA_DESTINO_INDISPONIVEL` | |
| 422 | `TRANSFERENCIA_PARA_PROPRIA_CONTA` | |
| 422 | `CATEGORIA_NAO_EDITAVEL` | |
| 422 | `IDEMPOTENCY_KEY_REUTILIZADA` | |
| 500 | `ERRO_INTERNO` | qualquer erro não tratado (sem stack trace na resposta) |

Exemplo:
```json
{ "type": "about:blank", "title": "Saldo insuficiente", "status": 422,
  "detail": "Saldo insuficiente para realizar a operação.", "instance": "/api/v1/transferencias/pix",
  "codigo": "SALDO_INSUFICIENTE" }
```

---

## 11. Infraestrutura

### compose.yaml
| serviço | imagem/porta |
|---|---|
| postgres | `postgres:16`, 5432. Script de init cria os databases `banco` e `notificacao` |
| rabbitmq | `rabbitmq:3.13-management`, 5672 e 15672 |
| mailpit | `axllent/mailpit`, 1025 e 8025 |
| banco-api | build `./banco-api`, 8080 |
| notificacao-worker | build `./notificacao-worker`, 8081 |

- Healthchecks em postgres e rabbitmq. As aplicações usam `depends_on` com `condition: service_healthy`.
- Variáveis vêm do `.env` (há um `.env.example` versionado; o `.env` vai no `.gitignore`):
  `JWT_SECRET`, `ADMIN_EMAIL`, `ADMIN_SENHA`, `NEXO_IA_HABILITADA`, `ANTHROPIC_API_KEY`, e as credenciais de Postgres e RabbitMQ.
- `docker compose up --build` sobe tudo do zero.

### CI (`.github/workflows/ci.yml`)
Roda em push e pull request para `main`: Java 21, `./mvnw -B verify` em `banco-api` e em `notificacao-worker`. Os testes usam Testcontainers, sem serviços extras no workflow.

### Fora do escopo
Kubernetes, front-end e observabilidade além do actuator health. O deploy público está definido na seção 16.

---

## 12. Testes obrigatórios

Integração com **Testcontainers** (PostgreSQL real e RabbitMQ real). Nos testes, a IA usa o `CategorizadorPorRegra`. Um teste unitário do `CategorizadorIa` usa um `ChatClient` mockado. Nenhum teste chama a API da Anthropic.

**Mínimo por área (cada item vira pelo menos um teste):**
- **Cadastro/login:** sucesso; e-mail duplicado; CPF duplicado; CPF inválido; senha fraca; login errado → 401; token expirado → 401.
- **Chaves Pix:** criar cada tipo; sexta chave → 422; chave duplicada → 409; apagar chave de outro → 404; consulta com máscara correta.
- **Depósito/saque:** sucesso com saldo e lançamento corretos; saque sem saldo; limites por operação; conta bloqueada.
- **Pix:** sucesso, com 2 lançamentos e saldos corretos; cada erro da lista 6.4, na ordem; limite noturno com `Clock` fixado em 21:00 e em 06:00; limite diário somando vários Pix.
- **Concorrência:**
  - Conta com R$ 100,00 e 10 threads fazendo Pix de R$ 20,00 ao mesmo tempo (chaves de idempotência diferentes): exatamente 5 sucessos e 5 `SALDO_INSUFICIENTE`, saldo final 0,00.
  - A→B e B→A, 20 vezes cada, em paralelo: nenhum deadlock, e a soma dos saldos se mantém.
- **Idempotência:** mesma chave e mesmo corpo executa uma única vez e devolve a mesma resposta; mesma chave com corpo diferente → 422; header ausente → 400; 5 requisições simultâneas com a mesma chave → 1 execução.
- **Outbox:** a operação grava 1 evento; o publisher marca `publicado_em`; com o RabbitMQ fora do ar, o evento continua pendente e é publicado quando o RabbitMQ volta.
- **Categorização:** cada linha da tabela 8.3; o consumer é idempotente; categoria de USUARIO não é sobrescrita; resposta inválida da IA → OUTROS.
- **Resumo:** totais e percentuais corretos; reutiliza a análise em cache; regenera depois de uma nova movimentação; mês vazio; mês futuro → 400.
- **Worker:** recebe um evento de Pix e envia 2 e-mails (verificar no `JavaMailSender` mockado ou com GreenMail); evento repetido não envia de novo; mensagem inválida vai para a DLQ depois das tentativas.
- **Segurança:** cliente acessando `/admin` → 403; cliente acessando o lançamento de outro → 404; admin sem conta chamando `/contas/me` → 403.

---

## 13. Fases de execução

Cada fase termina com `./mvnw verify` passando nos projetos que existem. **O Claude Code para no fim de cada fase e espera.**

### Fase 0 – Fundação
- Estrutura de pastas da seção 3, os dois projetos Spring Boot vazios que sobem, `compose.yaml` com postgres, rabbitmq e mailpit, `.env.example`, `.gitignore`, CI e um README esqueleto.
- Escolher e registrar as versões (seção 2 → seção 15).
- `Clock` bean, `ProblemDetail` global com `ERRO_INTERNO` e `DADOS_INVALIDOS`, springdoc configurado.
- **Pronto quando:** `docker compose up` sobe infra e as duas aplicações; `/actuator/health` responde UP nas duas; a CI passa.

### Fase 1 – Usuários e autenticação
- Tabela `usuario`, cadastro (ainda **sem** conta), login, JWT, Security, seed do admin, erros 401/403 em ProblemDetail.
- **Pronto quando:** os testes de cadastro, login e segurança da seção 12 que se aplicam passam.

### Fase 2 – Contas, chaves Pix, depósito, saque e extrato
- Tabelas `conta`, `chave_pix`, `transacao`, `lancamento`, `chave_idempotencia`.
- O cadastro passa a criar a conta.
- Endpoints 6.2, 6.3, `/depositos`, `/saques`, extrato (sem categoria ainda), lock pessimista e idempotência.
- **Pronto quando:** os testes de chaves, depósito, saque e idempotência passam.

### Fase 3 – Pix
- `/transferencias/pix` com todas as regras e limites, e lock em ordem de id.
- **Pronto quando:** os testes de Pix e de concorrência passam.

### Fase 4 – Outbox, RabbitMQ e notificacao-worker
- `outbox_evento` e `OutboxPublisher`, topologia 8.1, evento 8.2, worker completo (8.5) com Mailpit, retry e DLQ, e job de limpeza das chaves de idempotência.
- **Pronto quando:** um Pix feito pelo Swagger aparece como 2 e-mails no Mailpit (http://localhost:8025); os testes de outbox e do worker passam.

### Fase 5 – Categorização com IA e resumo mensal
- Consumer de categorização, `CategorizadorPorRegra`, `CategorizadorIa` (Spring AI), PATCH de categoria, resumo mensal com cache.
- **Pronto quando:** os testes de categorização e resumo passam; com `NEXO_IA_HABILITADA=true` e uma chave válida, um Pix com descrição "Almoço no restaurante" fica com a categoria ALIMENTACAO e origem IA (teste manual).

### Fase 6 – Administração e acabamento
- Endpoints 6.6.
- Swagger com descrição de cada endpoint e exemplos, e o botão "Authorize" funcionando com Bearer.
- README final: descrição, arquitetura, como rodar, decisões técnicas, como testar o fluxo no Swagger, e links para o RabbitMQ (15672) e o Mailpit (8025).
- `docs/diagramas`: diagrama de arquitetura e diagrama de sequência do Pix até o e-mail, em Mermaid dentro de `.md`.
- **Pronto quando:** todos os testes da seção 12 passam e o README permite que outra pessoa rode o projeto do zero.

### Fase 7 – Deploy público da demonstração
- Tudo o que está na seção 16.
- **Pronto quando:** o link público do Swagger abre; dá para fazer login com o usuário de demonstração e um Pix para o outro usuário de demonstração; o Pix aparece no extrato e, em até 1 minuto, com categoria; a notificação aparece no log do worker na Render; o README mostra o link e as credenciais de demonstração.

---

## 14. Fora do escopo (não fazer, nem "de brinde")
Front-end, refresh token, logout, recuperação de senha, rate limit, 2FA, Kafka, Redis, cartões, boleto, juros, rendimentos, investimentos, agendamento de Pix, Pix devolvido/estorno, multi-moeda, múltiplas contas por usuário, deploy em qualquer serviço diferente dos da seção 16, Kubernetes, métricas/Prometheus, templates HTML de e-mail, internacionalização.

---

## 15. Registro de decisões
Preenchido apenas pelo Reginaldo ou com a aprovação dele.

| Data | Decisão |
|---|---|
| 2026-12-14 | Versões: Spring Boot 4.2.0 / Spring AI 2.1.0 (Fase 0) |
| 2026-12-14 | Senha limitada a 72 bytes em UTF-8 (limite do BCrypt): no cadastro → 400 `DADOS_INVALIDOS`; no login, senha acima do limite → 401 `CREDENCIAIS_INVALIDAS` (Fase 1) |
| 2026-12-14 | Admin criado com nome "Administrador" e CPF nulo (a coluna `cpf` é nullable; o cadastro de clientes continua exigindo CPF) (Fase 1) |
| 2026-12-14 | A banco-api não sobe sem `ADMIN_EMAIL` e `ADMIN_SENHA` definidos (Fase 1) |
| 2026-12-14 | Na Fase 1 a resposta do cadastro traz `conta: null`; a Fase 2 passa a preenchê-la (Fase 1) |
| 2026-12-14 | Pacotes reorganizados em subpacotes por tipo dentro de cada funcionalidade (`controller`, `service`, `repository`, `model`, `dto`, `exception`, só os que tiverem arquivos); `shared/` com `exception`, `idempotencia`, `outbox` e `util`; `config/` sem subpacotes, recebendo as classes `@ConfigurationProperties` e o filtro JWT; validadores em `shared/util`; inicializador do admin em `usuario/service` (seção 3) (Fase 1) |
| 2026-12-14 | Rota /error liberada na SecurityConfig para que erros não tratados não virem 401 (Fase 1) |
| 2026-12-14 | Extrato: datas inclusivas em São Paulo; padrão de hoje−29 até hoje (30 dias); máximo de 90 dias contando as duas pontas; com só `fim`, `inicio = fim−29`; com só `inicio`, `fim = min(inicio+29, hoje)`; `inicio > fim` → 400 `DADOS_INVALIDOS` (Fase 2) |
| 2026-12-14 | Máscara do titular ignora as partículas de, da, do, dos, das, e ("Maria da Silva Souza" → "Maria S. S.") (Fase 2) |
| 2026-12-14 | Chave Pix CPF, EMAIL ou ALEATORIA enviada com `valor` → 400 `DADOS_INVALIDOS` (Fase 2) |
| 2026-12-14 | Paginação com `size` fora de 1–100 ou `page < 0` → 400 `DADOS_INVALIDOS` (Fase 2) |
| 2026-12-14 | Ordem das validações: depósito = limite → lock → conta bloqueada; saque = limite → lock → conta bloqueada → saldo; chave Pix = formato → lock da conta → limite de 5 → duplicada (Fase 2) |
| 2026-12-14 | Hash da idempotência = SHA-256 de método + caminho + corpo, sendo o corpo o DTO serializado de novo em JSON; a resposta repetida vem do `jsonb` gravado (a ordem das chaves pode mudar) (Fase 2) |
| 2026-12-14 | Usuário sem conta (criado antes da Fase 2) recebe 404 `RECURSO_NAO_ENCONTRADO` nas rotas de conta; não há migração de dados (Fase 2) |
| 2026-12-14 | Lançamento nasce com `atualizado_em = criado_em` (coluna NOT NULL), para o cache do resumo (seção 8.4) perceber novas movimentações (Fase 2) |
| 2026-12-14 | Bean `Clock` com precisão de microssegundos (a mesma do `timestamptz`), para o horário de uma resposta ser igual ao gravado no banco (Fase 2) |
| 2026-12-14 | Idempotência serializada por `pg_advisory_xact_lock` em (usuário + chave), pego antes de consultar a chave: requisições simultâneas com a mesma chave recebem exatamente a mesma resposta. Antes, num saque concorrente, a segunda podia receber `SALDO_INSUFICIENTE` em vez da resposta repetida. A falha na PK + releitura continua como rede de segurança (seção 7.2) (Fase 2) |
| 2026-12-14 | Pix: "ordem crescente de id" compara os UUIDs como texto hexadecimal (mesma ordem do tipo `uuid` do Postgres), não pelo `UUID.compareTo` do Java (Fase 3) |
| 2026-12-14 | Pix: antes do lock, a busca da chave e a checagem de própria conta leem só os ids das contas (projeções), para saldo, status e limite diário serem sempre lidos depois do `FOR UPDATE` (Fase 3) |
| 2026-12-14 | Pix: janela noturna das 20:00:00 às 05:59:59 de São Paulo (às 06:00 o limite noturno não vale mais) (Fase 3) |
| 2026-12-14 | Pix: limite diário = soma dos lançamentos `PIX_ENVIADO` da origem no dia civil de São Paulo + o valor atual; recusa quando passar de R$ 10.000,00. Os limites aceitam o valor exato (5.000,00, 1.000,00 e 10.000,00) (Fase 3) |
| 2026-12-14 | Retry dos consumers = 1 execução + 3 retentativas, esperando 1s, 2s e 4s (4 execuções no total); depois, rejeição sem requeue para a DLQ (Fase 4) |
| 2026-12-14 | Conversor das mensagens: `JacksonJsonMessageConverter` (Jackson 3) no lugar do `Jackson2JsonMessageConverter`, que é legado no Spring AMQP 4. O worker converte pelo tipo do parâmetro do listener (não depende do nome de classe da banco-api) (Fase 4) |
| 2026-12-14 | Remetente dos e-mails fixo no código: `Nexo Bank <nao-responda@nexobank.dev>` (Fase 4) |
| 2026-12-14 | DLQ: cada fila usa `x-dead-letter-exchange = banco.eventos.dlx` e `x-dead-letter-routing-key = <nome da fila>`; cada DLQ está ligada ao DLX por essa routing key (Fase 4) |
| 2026-12-14 | `OutboxPublisher`: publica os pendentes em ordem e, na primeira falha (erro, nack ou 5s sem confirmação), incrementa `tentativas` daquele evento e encerra o ciclo. O payload da outbox é publicado como está, com `messageId = eventoId` (Fase 4) |
| 2026-12-14 | Evento: `titularNome` = nome completo; `ocorridoEm` = `criada_em` da transação. Worker: `consumidor = notificacao`; numa retentativa, pula os lançamentos que já têm notificação gravada (Fase 4) |
| 2026-12-14 | E-mail em texto puro: assuntos da tabela 8.5 com valores em `R$ 1.234,56`; corpo com valor, data/hora de São Paulo (`dd/MM/yyyy HH:mm`), descrição (se houver) e saldo após a operação (Fase 4) |
| 2026-12-14 | Limpeza das chaves de idempotência: `@Scheduled(cron = "0 0 * * * *")` (a cada hora cheia), apagando as com mais de 24h pelo `Clock` (Fase 4) |
| 2026-12-14 | No worker, o consumidor de mensagens fica no subpacote `listener` (o "controller" das mensagens) (Fase 4) |
| 2026-12-14 | Botão "Authorize" (Bearer) do Swagger antecipado da Fase 6, para permitir testes manuais pelo Swagger. As descrições e os exemplos dos endpoints continuam na Fase 6 (Fase 4) |
| 2026-12-14 | Resumo sem o parâmetro `mes` usa o mês atual de São Paulo; formato `AAAA-MM` (inválido → 400) (Fase 5) |
| 2026-12-14 | Resposta da IA fora das 10 categorias → OUTROS com origem IA. Origem REGRA só quando a IA dá erro ou timeout e o `CategorizadorPorRegra` é usado. A resposta é normalizada antes de comparar (sem acento, maiúsculas, sem pontuação: "Alimentação." → ALIMENTACAO) (Fase 5) |
| 2026-12-14 | Análise da IA vazia ou com mais de 600 caracteres → texto por template, com `analiseGeradaPorIa = false` (Fase 5) |
| 2026-12-14 | O template do resumo usa o nome amigável da categoria ("Alimentação"); o JSON continua com o código. Com saídas categorizadas: "Em MM/AAAA você recebeu R$ X e gastou R$ Y. Sua maior categoria de gasto foi Z (N%)."; sem elas, só a primeira frase (Fase 5) |
| 2026-12-14 | IA ligada/desligada: o starter Anthropic fica sempre ativo (`claude-haiku-4-5`), com a chave `${ANTHROPIC_API_KEY:nao-configurada}` (marcador sem uso quando a IA está desligada). `nexo.ia.habilitada=true` com a chave vazia → a aplicação não sobe (Fase 5) |
| 2026-12-14 | Timeout de 10s nas chamadas à IA (categorização e análise do resumo), via `CompletableFuture`. O consumer decide as categorias (e chama a IA) fora da transação do banco e depois grava tudo numa transação curta (Fase 5) |
| 2026-12-14 | Consumer de categorização lê o lançamento com `FOR UPDATE` antes de checar a origem USUARIO, para um PATCH simultâneo do usuário nunca ser sobrescrito; cada categorização atualiza `atualizado_em` (Fase 5) |
| 2026-12-14 | PATCH de categoria: RECEITA, SAQUE ou valor desconhecido → 400 `DADOS_INVALIDOS`; saque (DEBITO) pode ser recategorizado (Fase 5) |
| 2026-12-14 | Resumo: `saidasPorCategoria` ordenada pelo total (maior primeiro; empate pelo nome); `percentual` com `HALF_UP`; mês sem lançamentos não grava cache; cache reaproveitado quando `gerado_em > max(atualizado_em)` (Fase 5) |
| 2026-12-14 | `CategorizadorPorRegra`: compara palavras inteiras, ignorando maiúsculas e acentos; categorias testadas em ordem fixa (a primeira com palavra conhecida vence) (Fase 5) |
| 2026-12-14 | `GET /admin/contas`: `status` opcional (sem ele, todas; inválido → 400); ordem da conta mais recente para a mais antiga; mesma paginação do extrato (Fase 6) |
| 2026-12-14 | `PATCH /admin/contas/{id}/bloqueio`: `bloqueada` obrigatório; para bloquear, `motivo` obrigatório e não vazio (até 200 caracteres); ao desbloquear, o motivo enviado é ignorado e gravado como nulo; resposta igual ao item da listagem (Fase 6) |
| 2026-12-14 | O bloqueio pelo admin lê a conta com `FOR UPDATE`, para não sobrescrever um saldo alterado por uma operação simultânea (Fase 6) |
| 2026-12-14 | No Swagger, cadastro e login aparecem sem exigência de token; os DTOs de requisição trazem exemplos realistas (Fase 6) |
| 2026-12-14 | Diagramas em imagem (`docs/diagramas/arquitetura.jpeg` e `sequencia-pix.png`), exibidos no README, no lugar do Mermaid em `.md` (Fase 6) |
| 2026-12-14 | Planos gratuitos conferidos antes da Fase 7: Render Free, Neon Free e CloudAMQP Little Lemur continuam disponíveis (Fase 7) |
| 2026-12-14 | `DEMO_SENHA` = `demo12345`, publicada no README; serviços `nexo-banco-api` e `nexo-notificacao-worker` (link `https://nexo-banco-api.onrender.com/swagger-ui.html`); deploy com `autoDeployTrigger: checksPass` (só com a CI verde) (Fase 7) |
| 2026-12-14 | Perfil prod: `server.port=${PORT}` (porta da Render); `DATABASE_URL` em JDBC com `user`, `password` e `sslmode=require` na própria URL; `spring.rabbitmq.addresses=${RABBITMQ_URL}` (`amqps://`); health de e-mail desligado no worker (sem SMTP) (Fase 7) |
| 2026-12-14 | Usuários demo com CPFs fixos e válidos (`628.809.199-59` e `104.808.001-38`), criados pelos services normais (cadastro → depósito do saldo inicial com a descrição "Saldo inicial da demonstração" → chave EMAIL), cada passo idempotente. Uma falha num usuário só gera aviso no log. Com o demo habilitado, `DEMO_SENHA` é obrigatória (Fase 7) |
| 2026-12-14 | Reset diário: `@Scheduled(cron = "0 0 4 * * *", zone = "America/Sao_Paulo")`; ajuste interno com lock, sem limites de operação e sem checar o status da conta; diferença zero não gera lançamento (Fase 7) |

---

## 16. Deploy público (Fase 7)

### 16.1 Onde cada parte roda
| Parte | Serviço | Plano |
|---|---|---|
| banco-api | Render (Web Service, Docker, região Oregon ou a mais próxima disponível no plano gratuito) | gratuito |
| notificacao-worker | Render (Web Service, Docker) – sobe como web service porque expõe `/actuator/health` | gratuito |
| PostgreSQL | Neon – um projeto com 2 databases: `banco` e `notificacao` | gratuito |
| RabbitMQ | CloudAMQP – instância "Little Lemur" | gratuito |

Se algum desses planos gratuitos não existir mais, o Claude Code **para e me pergunta**. Não troca de serviço por conta própria.

### 16.2 O que o Claude Code faz (no repositório)
- `application-prod.yml` em cada serviço, ativado por `SPRING_PROFILES_ACTIVE=prod`, contendo:
  - conexão com o banco pela variável `DATABASE_URL` no formato JDBC, com `sslmode=require`;
  - RabbitMQ pela variável `RABBITMQ_URL` (URI `amqps://` do CloudAMQP);
  - `server.forward-headers-strategy=framework`, para o Swagger usar `https` atrás do proxy da Render;
  - pool do Hikari com no máximo 5 conexões em cada serviço (limite do plano gratuito).
- **Valores fixos no perfil prod** (não dependem de variável):
  - `nexo.ia.habilitada=false` (ninguém gasta a chave da IA pela demonstração);
  - `nexo.notificacao.envio-email=false` (sem e-mails reais);
  - `nexo.demo.habilitado=true`.
- Dockerfiles com `-XX:MaxRAMPercentage=75` (a Render gratuita tem 512 MB).
- `render.yaml` (Blueprint) na raiz, declarando os 2 web services com `rootDir`, `dockerfilePath`, `healthCheckPath: /actuator/health`, `plan: free`, auto-deploy da `main` e as variáveis de ambiente marcadas `sync: false` (preenchidas por mim no painel).
- `docs/DEPLOY.md`: passo a passo **para eu executar**: criar o projeto no Neon e os 2 databases, criar a instância no CloudAMQP, conectar o Blueprint na Render, quais variáveis preencher em cada serviço e como conferir que funcionou.
- O Claude Code **não cria contas, não acessa painéis e não faz deploy**. Ele só prepara os arquivos e o guia.

### 16.3 Usuários de demonstração (perfil prod)
Com `nexo.demo.habilitado=true`, na inicialização, a banco-api cria estes usuários se ainda não existirem. A criação usa os services normais (cadastro + depósito), para extrato e eventos ficarem consistentes.

| Usuário | E-mail | Saldo inicial | Chave Pix |
|---|---|---|---|
| Ana Demo | `ana@demo.nexobank.dev` | R$ 5.000,00 | EMAIL |
| Bruno Demo | `bruno@demo.nexobank.dev` | R$ 1.000,00 | EMAIL |

- A senha dos dois vem da variável `DEMO_SENHA` e é publicada no README (é uma senha de demonstração, pública de propósito).
- **Reset diário:** um job `@Scheduled` às 04:00 (São Paulo), só com o demo habilitado, devolve os saldos de Ana e Bruno aos valores iniciais por meio de um lançamento de ajuste. Ele faz um depósito ou saque interno com a descrição "Ajuste diário da demonstração", sem passar pelos limites de operação, e grava o evento na outbox normalmente.
- Usuários criados por visitantes não são apagados.

### 16.4 README (atualização da Fase 7)
No topo do README, adicionar:
- o link do Swagger público;
- as credenciais de Ana e Bruno;
- um roteiro de teste de 5 passos: login com Ana → Authorize → consultar a chave `bruno@demo.nexobank.dev` → Pix de R$ 50 com a descrição "Almoço" → ver o extrato;
- o aviso: *"Hospedado em plano gratuito: a primeira requisição pode levar até 1 minuto enquanto o servidor acorda. Na demonstração, a IA e o envio de e-mails estão desativados. Para ver tudo funcionando, rode localmente com Docker."*

### 16.5 Testes da Fase 7
- O seed de demonstração cria os 2 usuários uma única vez (rodar duas vezes não duplica).
- O reset diário, com `Clock` fixado, devolve os saldos aos valores iniciais.
- O worker com `envio-email=false` grava a notificação e não chama o `JavaMailSender`.
