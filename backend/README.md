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

## Testes

```bash
./mvnw test
```

Os testes sobem um Postgres próprio com Testcontainers, então só precisam do Docker rodando.

## Organização

| Pacote | Conteúdo |
|---|---|
| `user` | Usuários |
| `account` | Conexões da Pluggy (`Item`) e contas |
| `transaction` | Transações e regras de categorização |
| `insight` | Alertas (assinaturas, aumentos, gastos fora do padrão) |
| `pluggy` | Cliente HTTP da API da Pluggy (Open Finance) |
| `sync` | Sincronização de contas e transações, com agendamento diário |
| `config` | Configurações gerais (relógio, agendamento) |
