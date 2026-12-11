# Leme: frontend (Next.js)

Interface do Leme: dashboard, transações, assinaturas e alertas, chat com o Claude e ajustes. É um PWA instalável no celular.

Toda a lógica (banco, Pluggy, IA, sincronização, login) está na **API Java** em `../backend`. Este projeto só desenha as telas.

## Como ele fala com a API

```
navegador ──► Next.js (servidor) ──► API Java ──► Postgres
              Server Components       Spring Boot
              Server Actions
```

- O navegador fala só com o Next. As páginas são renderizadas no servidor do Next, que chama a API (`lib/api.ts`). É o padrão **BFF** (*Backend for Frontend*): a API Java não precisa ficar exposta na internet nem configurar CORS.
- **Sessão:** no login, a API cria a sessão e devolve o cookie `LEME_SESSION`. O Next guarda esse cookie no navegador (HttpOnly) e o repassa à API em cada chamada.
- **CSRF:** a API exige o mesmo valor no cookie `XSRF-TOKEN` e no header `X-XSRF-TOKEN`. Quem chama é o servidor do Next, que gera o par a cada requisição. No navegador, a proteção fica com o Next, que confere a origem de toda Server Action.
- O chat (componente de cliente) chama `POST /api/chat` do Next, que repassa para a API.

## Rodando localmente

Precisa de Node.js 20+ e da API rodando (veja `../backend/README.md`).

```bash
npm install
cp .env.example .env.local   # API_URL=http://localhost:8080
npm run dev                  # http://localhost:3000
```

Usuários são criados pelo comando `create-user` do backend.

## Estrutura

| Pasta | Conteúdo |
|---|---|
| `app/(app)/` | Telas logadas: início, transações, chat, assinaturas e ajustes |
| `app/login/` | Tela de login |
| `app/actions.ts` | Server Actions (login, sair, categorizar, sincronizar, bancos, Telegram) |
| `app/api/chat/` | Repasse do chat para a API |
| `lib/api.ts` | Cliente da API: sessão, CSRF e erros (Problem Details) |
| `lib/types.ts` | Formatos do JSON da API |
| `components/` | Componentes visuais |
