# Leme: contexto do projeto

**Leme** é um assistente financeiro pessoal: dashboard e chat com IA sobre os dados bancários do usuário, obtidos via Open Finance (Meu Pluggy). Slogan: "Você no comando do seu dinheiro."
Uso pessoal (o dono e a namorada), mas o repositório também é **portfólio**: o dono está estudando para ser **desenvolvedor Java**.

## Estrutura do repositório

```
leme/
├── frontend/   Protótipo completo em Next.js 15 + TypeScript (já funciona sozinho).
│               Hoje acessa o banco direto; ao final, só vai consumir a API Java.
└── backend/    API em Java (Spring Boot), a ser construída do zero.
```

## Objetivo

Construir o backend em **Java 21 + Spring Boot 3 + Maven**, substituindo toda a lógica de servidor do frontend:
Spring Web, Spring Data JPA, Postgres, Flyway, Spring Security, validação com Bean Validation, testes com JUnit 5 + AssertJ (e Testcontainers quando fizer sentido).
Pacote base: `br.com.leme`. Organização por funcionalidade (`account`, `transaction`, `sync`, `insight`, `chat`, `auth`, `pluggy`, `ai`).

A lógica do frontend é a **especificação** do comportamento esperado. Leia antes de implementar cada parte:
- `frontend/db/schema.sql`: modelo de dados. Vira a primeira migração Flyway (`V1__schema.sql`).
- `frontend/lib/pluggy.ts`: cliente Pluggy. Use `GET /v2/transactions` com **paginação por cursor**: o campo `next` da resposta é uma query string pronta, que deve ser anexada **exatamente como veio** (re-encodar quebra o cursor base64). O endpoint antigo `/transactions` responde 410. A chave da API (`POST /auth`, campo `apiKey`, header `X-API-KEY`) vale 2 horas.
- `frontend/lib/sync.ts`: sincronização. DEBIT vira valor negativo e CREDIT positivo. Na primeira vez, 12 meses de histórico; depois, os últimos 20 dias.
- `frontend/lib/categorize.ts` + `frontend/lib/categories.ts`: categorias fixas; ordem regras do usuário → IA (modelo barato, em lotes) → categoria da Pluggy.
- `frontend/lib/insights.ts`: detecção de assinaturas e alertas. Funções puras, ideais para testes unitários; replique os mesmos casos.
- `frontend/lib/chat.ts`: chat com a API de Mensagens da Anthropic usando tool use (ferramentas `buscar_transacoes`, `resumo`, `assinaturas`, `saldos`).
- `frontend/lib/queries.ts`: consultas das telas. Viram os endpoints REST.
- Transferências, investimentos e pagamento de fatura **não contam como gasto**.

## Roteiro (uma etapa por vez, cada uma com commit próprio)

1. Projeto Spring Boot em `backend/` + entidades JPA + migração Flyway a partir do `schema.sql` + `docker-compose.yml` com Postgres para desenvolvimento.
2. Cliente da Pluggy (`RestClient`) + serviço de sincronização + `@Scheduled` diário.
3. Assinaturas e alertas como services, com testes JUnit cobrindo os casos de `insights.ts`.
4. API REST para as telas (visão geral, transações, assinaturas/alertas, configurações), com DTOs e tratamento de erros (`@RestControllerAdvice`).
5. Autenticação com Spring Security (login por e-mail e senha; sessão ou JWT, explicando a escolha).
6. Categorização e chat com o Claude.
7. Adaptar o `frontend/` para consumir a API (remover o acesso direto ao banco) e fazer o deploy. O backend não roda na Vercel: comparar opções como Render, Railway e Fly.io na época.

## Como trabalhar comigo (IMPORTANTE)

- Estou aprendendo Java e Spring. Trabalhamos em **modo par**: você escreve o código de cada parte, mas **sempre explica o que fez**, em português do Brasil e com os termos técnicos em inglês usados no mercado:
  - antes de escrever, diga em poucas linhas o plano da etapa e os conceitos envolvidos (ex.: o que é uma entidade JPA, injeção de dependência);
  - depois de escrever, explique as partes importantes linha por linha, especialmente anotações do Spring e decisões de design;
  - prefira passos pequenos: uma parte de cada vez, rodando e testando antes de seguir.
- Rode o build e os testes (`./mvnw test`) a cada passo e mostre o resultado.
- Ao fim de cada etapa: sugira a mensagem de commit (Conventional Commits, em português) e faça 2 ou 3 perguntas de entrevista sobre o que foi feito, para eu treinar. Espere eu responder e corrija minhas respostas.
- Código limpo e idiomático: records para DTOs, injeção por construtor, nada de lógica em controller, nomes em inglês no código e mensagens para o usuário em português.
- **Nunca** coloque segredos (chaves da Pluggy, da Anthropic, senha do banco) no código ou em commits. Use variáveis de ambiente e um `.env.example`.
