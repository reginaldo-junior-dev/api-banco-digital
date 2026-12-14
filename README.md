# Nexo Bank

API REST de um banco digital simulado (cadastro, conta, Pix, extrato), com mensageria em RabbitMQ, notificações por e-mail e categorização de transações com IA.

> Em construção. A especificação completa está em [`docs/ESPECIFICACAO.md`](docs/ESPECIFICACAO.md).

## Estrutura

- `banco-api/`: API principal (porta 8080)
- `notificacao-worker/`: consumidor de eventos que envia e-mails (porta 8081)

## Como rodar

Pré-requisitos: Docker e Docker Compose.

```bash
cp .env.example .env   # preencha os valores
docker compose up --build
```

| Serviço | Endereço |
|---|---|
| Swagger UI | http://localhost:8080/swagger-ui.html |
| Health da API | http://localhost:8080/actuator/health |
| Health do worker | http://localhost:8081/actuator/health |
| RabbitMQ (management) | http://localhost:15672 |
| Mailpit | http://localhost:8025 |

## Testes

Precisa do Docker rodando (Testcontainers):

```bash
cd banco-api && ./mvnw verify
cd notificacao-worker && ./mvnw verify
```
