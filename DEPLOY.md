# Deploy do Leme (gratuito)

| Peça | Onde | Plano |
|---|---|---|
| Banco Postgres | [Neon](https://neon.tech) | gratuito (não expira) |
| API Java | [Render](https://render.com) | gratuito ("dorme" sem uso) |
| Frontend Next.js | [Vercel](https://vercel.com) | gratuito |

```
navegador ──► Vercel (Next.js) ──► Render (API Java) ──► Neon (Postgres)
```

Faça nesta ordem: banco → API → usuários → frontend. Tudo funciona pelo navegador, inclusive no celular.
As chaves e senhas vão **só** nos painéis desses serviços, nunca no repositório nem em conversas.

> Antes de começar, faça o merge do Pull Request na `main`: o Render e a Vercel publicam a partir dessa branch.

## 1. Banco (Neon)

1. Crie a conta em neon.tech e um projeto (região **AWS US East (N. Virginia)**, a mesma da API, para ficar rápido).
2. Em **Connect**, desligue a opção **Connection pooling** e copie a connection string. Ela tem este formato:
   `postgresql://USUARIO:SENHA@ep-xxxx.us-east-1.aws.neon.tech/neondb?sslmode=require`
3. Separe as três partes, que vão virar variáveis da API:
   - `DB_URL` = `jdbc:postgresql://` + o que vem **depois do @** → `jdbc:postgresql://ep-xxxx.us-east-1.aws.neon.tech/neondb?sslmode=require`
   - `DB_USER` = o USUARIO
   - `DB_PASSWORD` = a SENHA

## 2. API (Render)

1. Crie a conta em render.com entrando com o GitHub.
2. **New → Web Service**, escolha o repositório `leme`.
3. Preencha:
   - **Language:** Docker
   - **Branch:** `main`
   - **Region:** Virginia (US East)
   - **Root Directory:** `backend`
   - **Instance Type:** Free
4. Em **Environment Variables**, adicione:

   | Variável | Valor |
   |---|---|
   | `DB_URL` | do passo 1.3 |
   | `DB_USER` | do passo 1.3 |
   | `DB_PASSWORD` | do passo 1.3 |
   | `PLUGGY_CLIENT_ID` | do dashboard da Pluggy |
   | `PLUGGY_CLIENT_SECRET` | do dashboard da Pluggy |
   | `ANTHROPIC_API_KEY` | do console da Anthropic (sem ela, o chat fica desligado) |
   | `COOKIE_SECURE` | `true` |

5. Em **Advanced → Health Check Path**, coloque `/actuator/health`.
6. **Deploy Web Service.** O primeiro build leva alguns minutos. Quando terminar, abra `https://SEU-SERVICO.onrender.com/actuator/health`: deve aparecer `{"status":"UP"}`.

Ao subir, a API cria as tabelas no Neon sozinha (Flyway).

## 3. Usuários (no Neon)

O plano gratuito do Render não tem terminal, então os usuários são criados no **SQL Editor** do Neon. Rode uma vez:

```sql
CREATE EXTENSION IF NOT EXISTS pgcrypto;
```

E, para cada pessoa (troque nome, e-mail e senha; mínimo de 8 caracteres):

```sql
INSERT INTO users (name, email, password_hash)
VALUES ('Seu Nome', 'voce@email.com', '{bcrypt}' || crypt('suaSenhaForte', gen_salt('bf', 10)));
```

O `crypt(..., gen_salt('bf'))` gera um hash **bcrypt**, o mesmo formato que a API usa; o prefixo `{bcrypt}` diz ao Spring Security qual algoritmo conferir. A senha em si nunca fica salva.

> Alternativa, com o PC: rodar o `create-user` localmente apontando `DB_URL`, `DB_USER` e `DB_PASSWORD` para o Neon (veja o README do backend).

## 4. Frontend (Vercel)

1. No projeto da Vercel (o mesmo do protótipo ou um novo), em **Settings → General**, defina **Root Directory** = `frontend`.
2. Em **Settings → Environment Variables**:
   - adicione `API_URL` = `https://SEU-SERVICO.onrender.com` (sem barra no final);
   - **apague** as antigas: `DATABASE_URL`, `SESSION_SECRET`, `CRON_SECRET`, `PLUGGY_*`, `ANTHROPIC_*`, `TELEGRAM_BOT_TOKEN`. Agora elas ficam só no Render.
3. Faça um novo deploy (**Deployments → Redeploy**).

## Checklist

- [ ] `https://SEU-SERVICO.onrender.com/actuator/health` responde `{"status":"UP"}`
- [ ] O login funciona no endereço da Vercel
- [ ] Em **Ajustes**, adicionar o ID do item da Pluggy e tocar em **Sincronizar agora**
- [ ] O chat responde a "Como estou este mês?"

## Como o plano gratuito se comporta

- **A API dorme** depois de uns 15 minutos sem uso. O primeiro acesso depois disso demora até cerca de 1 minuto; se der erro, recarregue a página.
- A **sincronização automática das 7h** só roda se a API estiver acordada nesse horário. Quando não rodar, use **Ajustes → Sincronizar agora**.
- Se isso incomodar, a mesma imagem Docker roda num plano pago do Render ou no Railway, sem mudar código.

## Problemas comuns

| Sintoma | Causa provável |
|---|---|
| Build ok, mas o deploy falha com erro de conexão no banco | `DB_URL` sem o prefixo `jdbc:postgresql://`, ou com usuário e senha dentro da URL |
| Login sempre volta para a tela de login | `API_URL` errado na Vercel, ou faltou o redeploy depois de mudar a variável |
| "E-mail ou senha incorretos" para um usuário criado no Neon | faltou o prefixo `{bcrypt}` no `INSERT` |
| Chat responde "O chat precisa da chave da Anthropic…" | `ANTHROPIC_API_KEY` não configurada no Render |
