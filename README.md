# Leme

**Você no comando do seu dinheiro.**

Assistente financeiro pessoal com dashboard e chat com IA, alimentado pelos seus dados bancários reais via Open Finance.

- Visão geral do mês, gastos por categoria e evolução dos últimos meses
- Transações com busca, filtros e categorização automática que aprende com suas correções
- Detecção de assinaturas e alertas (cobrança nova, aumento de preço, gasto fora do padrão, cobrança duplicada)
- Chat em linguagem natural: "quanto gastei com delivery este mês?"

## Arquitetura

| Parte | Tecnologias | Status |
|---|---|---|
| `backend/` | Java 21, Spring Boot 3, Spring Data JPA, Flyway, Spring Security, JUnit 5, Testcontainers, Postgres | API completa |
| `frontend/` | Next.js 15, React, TypeScript, PWA | Consome a API Java |

Integrações: [Pluggy](https://pluggy.ai) (Open Finance) e API da Anthropic (Claude).

## Rodando

1. Suba o Postgres e a API Java: [README do backend](backend/README.md).
2. Suba o frontend apontando para a API: [README do frontend](frontend/README.md).

O navegador fala só com o Next; o servidor do Next chama a API Java repassando o cookie de sessão (padrão BFF).

Para colocar no ar, veja o [guia de deploy](DEPLOY.md).

## Roteiro

- [x] 1. Projeto Spring Boot, entidades JPA e migrações Flyway
- [x] 2. Integração com a Pluggy e sincronização agendada
- [x] 3. Assinaturas e alertas, com testes
- [x] 4. API REST
- [x] 5. Autenticação com Spring Security
- [x] 6. Categorização e chat com IA
- [ ] 7. Frontend consumindo a API (feito) e deploy (pendente)
