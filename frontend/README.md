# Leme (frontend e protótipo em Next.js)

> Este é o protótipo original, completo e funcional sozinho. Ele serve de referência para o backend Java em `../backend` e, ao final da migração, vira só o frontend. Veja o README da raiz.

Web app com dashboard e chat com IA para as suas finanças, usando dados reais dos seus bancos via Open Finance (Meu Pluggy) e o Claude.

**O que ele faz**
- **Início:** saldo, gastos e entradas do mês (comparando com o mesmo período do mês anterior), gráfico por categoria, últimos 6 meses, próximas cobranças e contas.
- **Transações:** busca e filtros por categoria, conta e mês. Você pode corrigir a categoria, e o app aprende a correção para compras parecidas.
- **Alertas e assinaturas:** detecta cobranças recorrentes e mostra o custo por mês e por ano. Avisa sobre assinatura nova, aumento de preço, gasto fora do padrão, possível cobrança duplicada e categoria acima da média.
- **Conversar:** chat com o Claude, que consulta seus dados de verdade antes de responder ("quanto gastei com iFood em novembro?").
- **Instalável no celular** (PWA), multiusuário e com sincronização automática diária.
- **Telegram (opcional):** recebe os alertas por mensagem.

---

## 1. Contas de que você vai precisar (todas têm opção gratuita, exceto a API do Claude)

| Serviço | Para quê |
|---|---|
| [meu.pluggy.ai](https://meu.pluggy.ai) | Conectar seus bancos pelo Open Finance |
| [dashboard.pluggy.ai](https://dashboard.pluggy.ai) | Credenciais de desenvolvedor da Pluggy |
| [neon.tech](https://neon.tech) | Banco de dados Postgres gratuito |
| [console.anthropic.com](https://console.anthropic.com) | Chave da API do Claude (paga por uso; defina um limite de gastos lá) |
| [vercel.com](https://vercel.com) + GitHub | Hospedagem gratuita para uso pessoal |

## 2. Configurar a Pluggy

1. Crie a conta no **Meu Pluggy** e conecte seus bancos (botão de conectar → autorização do Open Finance no app do banco).
2. Crie a conta de desenvolvedor no **dashboard da Pluggy**.
3. Na personalização da lista de conectores, **adicione o conector "MeuPluggy"**.
4. Crie uma **aplicação de desenvolvimento**. Anote o `client_id` e o `client_secret`.
5. Abra a **aplicação de demonstração (Demo)** no dashboard, escolha o MeuPluggy e faça a autorização. **Repita uma vez para cada banco** que você conectou no Meu Pluggy.
6. Cada autorização gera um **item**. Copie o **ID do item** (um código de 36 caracteres, tipo `1a2b3c4d-...`). Ele aparece ao concluir a conexão e na lista de itens/conexões do dashboard.

> A interface da Pluggy muda de tempos em tempos. Se algum botão estiver com outro nome, o guia oficial é este: <https://github.com/pluggyai/meu-pluggy>

## 3. Rodar no seu computador

Precisa de Node.js 20 ou mais novo.

```bash
npm install
cp .env.example .env.local      # depois preencha os valores
npm run db:setup                # cria as tabelas
npm run user:create -- "Seu Nome" voce@email.com umaSenhaForte
npm run dev                     # abre em http://localhost:3000
```

No `.env.local`:
- `DATABASE_URL`: no Neon, crie um projeto e copie a *connection string*.
- `SESSION_SECRET` e `CRON_SECRET`: valores aleatórios longos (`openssl rand -hex 32`).
- `PLUGGY_CLIENT_ID` / `PLUGGY_CLIENT_SECRET`: do passo 2.4.
- `ANTHROPIC_API_KEY`: do console da Anthropic.

Depois entre no app, vá em **Ajustes → Adicionar banco**, cole o ID do item de cada banco e clique em **Sincronizar agora**. A primeira sincronização puxa 12 meses de histórico e categoriza tudo com a IA, então pode levar um minuto.

## 4. Colocar no ar (Vercel)

1. Suba o projeto para um repositório **privado** no GitHub.
2. Na Vercel: **Add New → Project**, importe o repositório.
3. Em **Environment Variables**, cole as mesmas variáveis do `.env.local`.
4. Clique em **Deploy**. Pronto: você ganha um endereço `https://seu-projeto.vercel.app`.
5. O `vercel.json` já agenda a sincronização automática **uma vez por dia** (10h UTC, 7h em Brasília). A Vercel envia o `CRON_SECRET` sozinha.

**Instalar no celular:** no iPhone, abra o endereço no Safari → Compartilhar → *Adicionar à Tela de Início*. No Android, abra no Chrome → menu ⋮ → *Instalar app*. Ele abre em tela cheia, como um app.

## 5. Adicionar outra pessoa (ex.: sua namorada)

```bash
npm run user:create -- "Nome Dela" ela@email.com senhaDela
```

Ela conecta os bancos no **Meu Pluggy** dela. Depois, a autorização do MeuPluggy na aplicação Demo do **seu** dashboard Pluggy precisa ser feita com o login dela (pode ser no celular dela). Ela entra no Leme com o próprio usuário e adiciona os IDs dos itens dela em Ajustes.

**Privacidade:** nesse formato, os dados dela ficam no seu banco de dados e passam pela sua chave da Pluggy e do Claude. Combinem isso antes. A alternativa mais privada é ela fazer o próprio deploy, com as próprias contas.

## 6. Alertas no Telegram (opcional)

1. No Telegram, fale com o **@BotFather**, crie um bot e copie o token para `TELEGRAM_BOT_TOKEN`.
2. Mande qualquer mensagem para o seu bot.
3. Descubra seu chat ID (por exemplo com o **@userinfobot**) e cole em **Ajustes → Alertas no Telegram**.

---

## Como funciona por dentro

```
Meu Pluggy ──► API Pluggy (/accounts, /v2/transactions com cursor)
                    │  sincronização diária (cron) ou manual
                    ▼
              Postgres (Neon) ── regras suas ─► categorização ◄── Claude Haiku (lotes)
                    │
       ┌────────────┼──────────────┬─────────────────┐
   Dashboard    Transações   Assinaturas/alertas   Chat (Claude + ferramentas
                                   │                que consultam o banco)
                                   └─► Telegram (opcional)
```

- `lib/pluggy.ts`: cliente da API da Pluggy (sem SDK).
- `lib/sync.ts`: sincronização. Normaliza o sinal (saída negativa, entrada positiva).
- `lib/categorize.ts`: suas regras primeiro, depois IA, depois a categoria da Pluggy.
- `lib/insights.ts`: detecção de assinaturas e alertas (sem IA, só regras).
- `lib/chat.ts`: o chat. O Claude usa ferramentas (`buscar_transacoes`, `resumo`, `assinaturas`, `saldos`) para consultar seus dados e não inventa números.
- Transferências entre contas, investimentos e pagamento de fatura **não contam como gasto**, para não contar a mesma despesa duas vezes.

## Limites conhecidos

- O **Meu Pluggy gratuito** é para uso pessoal (até 5 conexões por titular) e não tem SLA. Para oferecer o app a outras pessoas como serviço, é preciso o plano pago da Pluggy.
- Os dados são atualizados **uma vez por dia** (é a frequência com que o Meu Pluggy atualiza as conexões).
- A detecção de assinaturas olha cobranças **mensais**. Anuais ainda não são detectadas.
- O plano gratuito da Vercel (Hobby) é para uso pessoal e não comercial.
