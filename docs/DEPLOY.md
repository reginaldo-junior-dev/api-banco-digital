# Deploy da demonstração pública

Passo a passo para publicar a demonstração usando só planos gratuitos:

| Parte | Serviço | Plano |
|---|---|---|
| banco-api e notificacao-worker | [Render](https://render.com) (2 Web Services com Docker) | Free |
| PostgreSQL (databases `banco` e `notificacao`) | [Neon](https://neon.tech) | Free |
| RabbitMQ | [CloudAMQP](https://www.cloudamqp.com) | Little Lemur (free) |

O repositório já tem tudo o que a Render precisa: o `render.yaml` (Blueprint) na raiz e o perfil `prod` (`application-prod.yml`) em cada serviço. Você só cria as contas, copia as URLs e preenche as variáveis.

> Na demonstração, a IA e o envio de e-mails ficam **desligados** (fixo no perfil `prod`): não é preciso chave da Anthropic nem servidor de e-mail.

---

## 1. Neon (PostgreSQL)

1. Crie uma conta em https://neon.tech e um **projeto** (região sugerida: *AWS US West (Oregon)*, perto da Render).
2. No projeto, abra **Databases** e crie dois databases: `banco` e `notificacao`. Se o Neon já tiver criado um database padrão (como `neondb`), ele pode ficar; não é usado.
3. Abra **Connect** (ou *Connection Details*), escolha o database e copie a *connection string*. Ela vem neste formato:
   ```
   postgresql://USUARIO:SENHA@HOST/banco?sslmode=require
   ```
4. Monte as duas URLs no **formato JDBC**, que é o que a aplicação usa:
   ```
   jdbc:postgresql://HOST/banco?user=USUARIO&password=SENHA&sslmode=require
   jdbc:postgresql://HOST/notificacao?user=USUARIO&password=SENHA&sslmode=require
   ```
   Exemplo (valores fictícios):
   ```
   jdbc:postgresql://ep-cool-sound-123456.us-west-2.aws.neon.tech/banco?user=neondb_owner&password=AbC123xyz&sslmode=require
   ```
   - Use o **host sem `-pooler`** (conexão direta): as migrations do Flyway funcionam melhor assim.
   - Se a senha tiver caracteres especiais (`&`, `?`, `@`, `#`, `%`), troque-os pelo código de URL (`&` → `%26`, `?` → `%3F`, `@` → `%40`, `#` → `%23`, `%` → `%25`).

As tabelas são criadas automaticamente pelo Flyway na primeira subida de cada serviço.

## 2. CloudAMQP (RabbitMQ)

1. Crie uma conta em https://www.cloudamqp.com e uma instância com o plano **Little Lemur** (free). Região sugerida: *US-West-2 (Oregon)*.
2. Abra a instância e copie a **AMQP URL**. Ela vem neste formato:
   ```
   amqps://USUARIO:SENHA@HOST/VHOST
   ```
   Use a URL que começa com `amqps://` (com TLS). As filas e exchanges são criadas automaticamente pelas aplicações.

## 3. Render (as duas aplicações)

1. Crie uma conta em https://render.com e conecte o seu GitHub.
2. Clique em **New → Blueprint** e escolha o repositório `api-banco-digital`. A Render lê o `render.yaml` e mostra os dois serviços: `nexo-banco-api` e `nexo-notificacao-worker`.
3. Preencha as variáveis pedidas:

   **nexo-banco-api**

   | Variável | Valor |
   |---|---|
   | `DATABASE_URL` | A URL JDBC do database **`banco`** (passo 1.4) |
   | `RABBITMQ_URL` | A URL `amqps://` do CloudAMQP (passo 2.2) |
   | `JWT_SECRET` | Um segredo forte com **32 caracteres ou mais** (veja abaixo como gerar) |
   | `ADMIN_EMAIL` | O e-mail do administrador (ex.: `admin@nexobank.dev`) |
   | `ADMIN_SENHA` | Uma senha forte só sua (não use a do `.env.example`) |
   | `DEMO_SENHA` | `demo12345` (a senha pública da Ana e do Bruno, publicada no README) |

   **nexo-notificacao-worker**

   | Variável | Valor |
   |---|---|
   | `DATABASE_URL` | A URL JDBC do database **`notificacao`** (passo 1.4) |
   | `RABBITMQ_URL` | A **mesma** URL `amqps://` usada na banco-api |

   `SPRING_PROFILES_ACTIVE=prod` já vem preenchida pelo `render.yaml`.

   Para gerar o `JWT_SECRET` (qualquer um dos comandos):
   ```bash
   openssl rand -base64 48
   python -c "import secrets; print(secrets.token_urlsafe(48))"
   ```

4. Clique em **Apply**. A primeira build leva alguns minutos (download do Maven e das dependências).
5. A partir daí, cada push na `main` faz um novo deploy **depois que a CI (GitHub Actions) passar** (`autoDeployTrigger: checksPass`).

> As variáveis com `sync: false` só são pedidas na criação do Blueprint. Para trocar uma depois, use o painel: serviço → **Environment**.

## 4. Conferindo se funcionou

1. **Health:** abra `https://nexo-banco-api.onrender.com/actuator/health` e `https://nexo-notificacao-worker.onrender.com/actuator/health`. Os dois devem responder `{"status":"UP"}`. A primeira requisição pode levar até 1 minuto (o serviço "acorda").
2. **Swagger:** abra `https://nexo-banco-api.onrender.com/swagger-ui.html`.
3. **Login demo:** em `POST /api/v1/auth/login`, use `{ "email": "ana@demo.nexobank.dev", "senha": "demo12345" }`, copie o token e clique em **Authorize**.
4. **Pix:** `POST /api/v1/transferencias/pix` com um UUID no `Idempotency-Key` e:
   ```json
   { "chaveDestino": "bruno@demo.nexobank.dev", "valor": 50.00, "descricao": "Almoço" }
   ```
5. **Extrato:** `GET /api/v1/contas/me/extrato`. O Pix aparece na hora e, **em até 1 minuto**, com `categoria: ALIMENTACAO` e origem `REGRA`.
6. **Notificação:** no painel da Render, abra o `nexo-notificacao-worker` → **Logs**. Devem aparecer linhas `Notificação registrada (envio de e-mail desativado)`.

Se tudo isso funcionou, a demonstração está no ar. Os saldos da Ana (R$ 5.000,00) e do Bruno (R$ 1.000,00) voltam ao valor inicial todo dia às 04:00 (horário de Brasília).

### Se a URL da Render for diferente

Se o nome `nexo-banco-api` já estiver em uso, a Render gera outro endereço (ex.: `nexo-banco-api-abcd.onrender.com`). Nesse caso, troque o link do Swagger no topo do `README.md` pelo endereço real mostrado no painel do serviço.

## 5. Problemas comuns

| Sintoma | Causa provável | O que fazer |
|---|---|---|
| A primeira requisição demora ~1 minuto | O plano gratuito "dorme" após 15 min sem uso | Normal. Espere e tente de novo |
| O Pix não ganha categoria nem gera notificação por um tempo | O worker ou a API estavam dormindo; as mensagens ficam na fila | Acesse o health dos dois serviços para acordá-los |
| Deploy falha com erro de conexão no banco | `DATABASE_URL` sem o prefixo `jdbc:`, com o formato `usuario:senha@host`, ou senha com caractere especial sem codificar | Refaça a URL conforme o passo 1.4 |
| Erro de SSL no banco | Faltou `sslmode=require` | Inclua `&sslmode=require` no fim da URL |
| Erro de conexão no RabbitMQ | URL `amqp://` (sem TLS) ou copiada incompleta | Use a URL `amqps://` completa do CloudAMQP |
| A API não sobe e o log fala de `JWT_SECRET`, `ADMIN_*` ou `DEMO_SENHA` | Variável vazia ou `JWT_SECRET` curto | Preencha a variável no painel (Environment) |
| Health do worker DOWN | Perfil `prod` não ativo | Confira `SPRING_PROFILES_ACTIVE=prod` no painel |
| Pouca memória / reinícios | 512 MB do plano gratuito | Os Dockerfiles já limitam a heap a 75% da memória; se persistir, veja os logs |
