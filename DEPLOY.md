# Deploy do Leme

São três peças: **Postgres**, **API Java** (Docker) e **frontend Next.js**.

```
navegador ──► Next.js (Vercel) ──► API Java (Docker) ──► Postgres
```

O navegador só fala com o Next. A API precisa de um endereço HTTPS que o servidor do Next consiga acessar.

## 1. Postgres

Use o Postgres gerenciado do mesmo serviço que hospedar a API (Render, Railway e Fly.io oferecem), ou um externo como o Neon. Anote a URL de conexão.

As tabelas são criadas sozinhas pelo Flyway quando a API sobe.

## 2. API Java

O `backend/Dockerfile` funciona em qualquer serviço que construa imagens Docker a partir do repositório:
- **Pasta raiz do serviço / contexto do Docker:** `backend`
- **Health check:** `GET /actuator/health` (responde `{"status":"UP"}`)
- **Porta:** o serviço informa na variável `PORT`; a API usa a que vier (padrão 8080)
- **Memória:** pelo menos 512 MB; 1 GB é mais folgado. A JVM usa até 75% da memória do container.

### Variáveis de ambiente

| Variável | Valor |
|---|---|
| `DB_URL` | `jdbc:postgresql://HOST:PORTA/BANCO?sslmode=require`. Atenção: começa com `jdbc:`; a URL `postgres://usuario:senha@host/banco` do painel precisa ser convertida, com usuário e senha nas duas variáveis abaixo |
| `DB_USER` | usuário do banco |
| `DB_PASSWORD` | senha do banco |
| `PLUGGY_CLIENT_ID` / `PLUGGY_CLIENT_SECRET` | credenciais do dashboard da Pluggy |
| `ANTHROPIC_API_KEY` | chave da Anthropic (opcional: sem ela o chat fica indisponível e a categorização usa regras + Pluggy) |
| `COOKIE_SECURE` | `true` |
| `SYNC_SCHEDULER_ENABLED` | `true` (sincroniza todo dia às 7h de Brasília). Se o plano do serviço "dorme" sem uso, o agendamento só roda com a app acordada |

As chaves vão **só** no painel do serviço, nunca no repositório.

### Criar os usuários

Com a API no ar, rode uma vez, no shell/console do serviço (ou localmente apontando `DB_URL` para o banco de produção):

```bash
java -jar app.jar create-user --server.port=0 --name="Seu Nome" --email=voce@email.com --password=umaSenhaForte
```

## 3. Frontend (Vercel)

1. Na Vercel, importe o repositório e defina **Root Directory** = `frontend`.
2. Variável de ambiente: `API_URL` = endereço HTTPS da API (ex.: `https://leme-api.exemplo.com`), sem barra no final.
3. Remova as variáveis antigas do protótipo (`DATABASE_URL`, `SESSION_SECRET`, `CRON_SECRET`, chaves da Pluggy e da Anthropic): agora elas ficam só na API.
4. Faça o deploy e entre com o usuário criado no passo 2.

## Checklist depois do deploy

- [ ] `https://SUA-API/actuator/health` responde `{"status":"UP"}`
- [ ] Login funciona e o cookie `LEME_SESSION` aparece como HttpOnly e Secure
- [ ] Em Ajustes, adicionar o ID do item da Pluggy e clicar em **Sincronizar agora**
- [ ] O chat responde a "Como estou este mês?"
