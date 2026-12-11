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
| `backend/` | Java 21, Spring Boot 3, Spring Data JPA, Flyway, Spring Security, JUnit 5, Postgres | Em construção |
| `frontend/` | Next.js 15, React, TypeScript, PWA | Protótipo funcional |

Integrações: [Pluggy](https://pluggy.ai) (Open Finance) e API da Anthropic (Claude).

## Rodando

Por enquanto, o protótipo completo roda sozinho a partir de `frontend/`. Veja o [README do frontend](frontend/README.md).
O backend tem instruções próprias no [README do backend](backend/README.md).

## Roteiro

- [x] 1. Projeto Spring Boot, entidades JPA e migrações Flyway
- [ ] 2. Integração com a Pluggy e sincronização agendada
- [ ] 3. Assinaturas e alertas, com testes
- [ ] 4. API REST
- [ ] 5. Autenticação com Spring Security
- [ ] 6. Categorização e chat com IA
- [ ] 7. Frontend consumindo a API e deploy
