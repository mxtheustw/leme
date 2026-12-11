# Leme: backend (Java + Spring Boot)

API do Leme em Java 21 + Spring Boot 3. O plano completo está no `CLAUDE.md` da raiz.

## Rodando localmente

Pré-requisitos: Java 21 e Docker (o Maven vem junto, pelo `mvnw`).

1. Na raiz do repositório, copie `.env.example` para `.env` e defina `DB_PASSWORD`.
2. Suba o Postgres de desenvolvimento (na raiz):

   ```bash
   docker compose up -d
   ```

3. Rode a API (em `backend/`, com as variáveis do `.env` carregadas no terminal):

   ```bash
   ./mvnw spring-boot:run
   ```

   Na primeira execução o Flyway cria as tabelas (`src/main/resources/db/migration`).

4. Crie seu usuário (cria ou atualiza a senha, e encerra):

   ```bash
   ./mvnw spring-boot:run -Dspring-boot.run.arguments="create-user --name='Seu Nome' --email=voce@email.com --password=suaSenha"
   ```

   Usuários criados pelo frontend antigo continuam entrando com a mesma senha:
   o hash scrypt é convertido para BCrypt no primeiro login.

## Autenticação

Login por e-mail e senha com **sessão** (Spring Security + Spring Session JDBC):
a sessão fica no Postgres, então o login sobrevive a reinícios e deploys, e o logout vale na hora.

1. `GET /api/auth/csrf`: devolve o token CSRF e grava o cookie `XSRF-TOKEN`.
2. `POST /api/auth/login` com `{"email", "password"}` e o header `X-XSRF-TOKEN`: grava o cookie `LEME_SESSION` (HttpOnly).
3. Nas requisições seguintes, o navegador envia o cookie de sessão; as que alteram dados (POST, PUT, PATCH, DELETE) também levam o header `X-XSRF-TOKEN` com o valor do cookie `XSRF-TOKEN`.
4. `POST /api/auth/logout` encerra a sessão.

## Endpoints

Todos exigem login, exceto `POST /api/auth/login` e `GET /api/auth/csrf`.
Erros seguem o formato Problem Details (RFC 9457).

| Método | Caminho | Tela |
|---|---|---|
| GET | `/api/overview?month=2026-12` | Visão geral |
| GET | `/api/transactions?q=&category=&from=&to=&account=&limit=` | Transações |
| PATCH | `/api/transactions/{id}/category` | Corrigir categoria (`remember` cria regra) |
| GET | `/api/categories` | Lista de categorias |
| GET | `/api/subscriptions` | Assinaturas |
| GET | `/api/alerts?limit=`, `/api/alerts/unread-count` | Alertas |
| POST | `/api/alerts/read-all` | Marcar alertas como lidos |
| GET | `/api/accounts` | Contas e saldos |
| GET, POST, DELETE | `/api/items`, `/api/items/{id}` | Conexões com bancos |
| POST | `/api/sync` | Sincronizar agora |
| GET, PUT | `/api/me`, `/api/me/telegram` | Usuário e Telegram |

## Testes

```bash
./mvnw test
```

Os testes sobem um Postgres próprio com Testcontainers, então só precisam do Docker rodando.

## Organização

| Pacote | Conteúdo |
|---|---|
| `auth` | Login, sessão, CSRF e senhas (Spring Security) |
| `user` | Usuários e comando `create-user` |
| `account` | Conexões da Pluggy (`Item`) e contas |
| `transaction` | Transações e regras de categorização |
| `insight` | Alertas (assinaturas, aumentos, gastos fora do padrão) |
| `pluggy` | Cliente HTTP da API da Pluggy (Open Finance) |
| `sync` | Sincronização de contas e transações, com agendamento diário |
| `overview` | Visão geral (junta contas, totais, gráficos, assinaturas e alertas) |
| `web` | Tratamento de erros e usuário atual |
| `config` | Configurações gerais (relógio, agendamento) |
