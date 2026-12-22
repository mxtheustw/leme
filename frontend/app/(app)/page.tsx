import Link from "next/link";
import { api } from "@/lib/api";
import { requireUser } from "@/lib/auth";
import { dateBR, money, monthLong } from "@/lib/format";
import type { Account, Overview as OverviewData } from "@/lib/types";
import { BalanceCard } from "@/components/BalanceCard";
import { CategoryRank } from "@/components/charts";
import { Icon } from "@/components/Icon";
import { MonthChart } from "@/components/MonthChart";
import { MonthNav } from "@/components/MonthNav";
import { QuickActions } from "@/components/QuickActions";
import { Toast } from "@/components/Toast";
import { TxList } from "@/components/TxList";

function greeting() {
  const h = Number(new Intl.DateTimeFormat("pt-BR", { hour: "numeric", hour12: false, timeZone: "America/Sao_Paulo" }).format(new Date()));
  return h < 12 ? "Bom dia" : h < 18 ? "Boa tarde" : "Boa noite";
}

/** Linha de data no topo do cartão: "SEG 22 DEZ" · "DIA 22/31" (ou o mês, se for um mês passado). */
function dateLine(month: string, current: boolean): [string, string] {
  const [y, m] = month.split("-").map(Number);
  const daysInMonth = new Date(Date.UTC(y, m, 0)).getUTCDate();
  if (!current) return [monthLong(month), `${daysInMonth} dias`];
  const now = new Date();
  const fmt = (o: Intl.DateTimeFormatOptions) => new Intl.DateTimeFormat("pt-BR", { ...o, timeZone: "America/Sao_Paulo" }).format(now).replace(/\./g, "");
  return [`${fmt({ weekday: "short" })} ${fmt({ day: "2-digit" })} ${fmt({ month: "short" })}`, `Dia ${Number(fmt({ day: "numeric" }))}/${daysInMonth}`];
}

export default async function Overview({ searchParams }: { searchParams: Promise<{ mes?: string; ok?: string; erro?: string }> }) {
  const user = await requireUser();
  const { mes, ok, erro } = await searchParams;
  const month = mes && /^\d{4}-\d{2}$/.test(mes) ? mes : undefined;

  // Os cálculos (mês anterior cortado no mesmo dia, próximas cobranças etc.) ficam na API Java.
  const [data, accounts] = await Promise.all([
    api<OverviewData>(`/api/overview${month ? `?month=${month}` : ""}`),
    api<Account[]>("/api/accounts"),
  ]);

  const firstName = user.name.split(" ")[0];
  const { totals, spentChangePercent: delta, upcomingSubscriptions: upcoming } = data;
  const unreadAlerts = data.latestAlerts.filter((a) => !a.read);
  const banks = accounts.filter((a) => a.type === "BANK");
  const cards = accounts.filter((a) => a.type === "CREDIT");

  if (!accounts.length) {
    return (
      <div className="stack">
        <div className="page-head">
          <div>
            <div className="eyebrow">{greeting()}, {firstName} 👋</div>
            <h1>Bem-vindo ao Leme</h1>
          </div>
        </div>
        <div className="card">
          <div className="empty" style={{ padding: "40px 16px" }}>
            <span className="icon-bubble accent"><Icon name="bank" /></span>
            <b style={{ color: "var(--text)", fontSize: "1rem" }}>Nenhuma conta conectada ainda</b>
            <span>Conecte seus bancos pelo Meu Pluggy para ver seu dinheiro aqui.</span>
            <Link href="/config" className="btn" style={{ marginTop: 10 }}>Conectar banco</Link>
          </div>
        </div>
      </div>
    );
  }

  return (
    <div className="stack">
      <Toast ok={ok} error={erro} />
      <div className="page-head">
        <div>
          <div className="eyebrow">{greeting()}, {firstName} 👋</div>
          <h1>{data.currentMonth ? "Seu mês até agora" : "Resumo do mês"}</h1>
        </div>
        <MonthNav month={data.month} isCurrent={data.currentMonth} />
      </div>

      <BalanceCard
        dateLine={dateLine(data.month, data.currentMonth)}
        cash={data.cash}
        accountsLabel={banks.length > 1 ? ` · ${banks.length} contas` : ""}
        income={totals.income}
        spent={totals.spent}
        changePercent={delta}
        months={data.lastMonths}
      />

      <QuickActions assistant={user.assistant} />

      {unreadAlerts.length > 0 && (
        <section className="card">
          <div className="card-head">
            <div className="row">
              <span className="icon-bubble warn"><Icon name="alert" /></span>
              <h2>Merece sua atenção</h2>
            </div>
            <Link href="/assinaturas" className="link-more">Ver tudo <Icon name="chevronRight" size={14} /></Link>
          </div>
          {unreadAlerts.slice(0, 3).map((a) => (
            <div key={a.id} className="alert">
              <span className="icon-bubble warn"><Icon name="bell" /></span>
              <div>
                <b>{a.title}</b>
                <div className="small muted">{a.body}</div>
              </div>
            </div>
          ))}
        </section>
      )}

      <div className="grid wide-left">
        <section className="card">
          <div className="card-head">
            <div>
              <h2>Entradas × gastos</h2>
              <div className="sub">Últimos 6 meses · toque numa barra para ver o mês</div>
            </div>
          </div>
          <MonthChart data={data.lastMonths} active={data.month} />
          <div className="legend-row" style={{ marginTop: 10 }}>
            <span><i className="key" style={{ background: "var(--series-income)" }} />Entradas</span>
            <span><i className="key" style={{ background: "var(--series-spend)" }} />Gastos</span>
          </div>
        </section>

        <section className="card">
          <div className="card-head">
            <div>
              <h2>Para onde foi o dinheiro</h2>
              <div className="sub">Gastos por categoria</div>
            </div>
          </div>
          <CategoryRank data={data.categories} month={data.month} />
        </section>
      </div>

      <div className="grid wide-left">
        <section className="card">
          <div className="card-head">
            <h2>Últimas transações</h2>
            <Link href="/transacoes" className="link-more">Ver extrato <Icon name="chevronRight" size={14} /></Link>
          </div>
          <TxList txs={data.recentTransactions} />
        </section>

        <div className="stack">
          <section className="card">
            <div className="card-head">
              <h2>Contas e cartões</h2>
            </div>
            <ul className="list">
              {banks.map((a) => (
                <li key={a.id} className="item">
                  <span className="cat-icon sm" aria-hidden><Icon name="bank" size={17} /></span>
                  <div style={{ minWidth: 0 }}>
                    <div className="item-title">{a.name}</div>
                    <div className="item-meta">Conta</div>
                  </div>
                  <span className="item-amount">{money(a.balance)}</span>
                </li>
              ))}
              {cards.map((a) => {
                const used = a.creditLimit ? Math.min(a.balance / a.creditLimit, 1) : null;
                return (
                  <li key={a.id} className="item">
                    <span className="cat-icon sm" aria-hidden><Icon name="card" size={17} /></span>
                    <div style={{ minWidth: 0 }}>
                      <div className="item-title">{a.name}</div>
                      <div className="item-meta">
                        Fatura{a.creditLimit ? ` · limite ${money(a.creditLimit)}` : ""}
                      </div>
                      {used !== null && (
                        <div className="meter" title={`${Math.round(used * 100)}% do limite usado`}>
                          <span className={used > 0.8 ? "warn" : ""} style={{ width: `${Math.max(used * 100, 1)}%` }} />
                        </div>
                      )}
                    </div>
                    <span className="item-amount">{money(a.balance)}</span>
                  </li>
                );
              })}
            </ul>
          </section>

          <section className="card">
            <div className="card-head">
              <h2>Próximas cobranças</h2>
              <Link href="/assinaturas" className="link-more">Assinaturas <Icon name="chevronRight" size={14} /></Link>
            </div>
            {upcoming.length ? (
              <ul className="list">
                {upcoming.map((s) => (
                  <li key={s.key} className="item">
                    <span className="cat-icon sm" aria-hidden><Icon name="calendar" size={17} /></span>
                    <div style={{ minWidth: 0 }}>
                      <div className="item-title">{s.name}</div>
                      <div className="item-meta">{dateBR(s.nextDate)}</div>
                    </div>
                    <span className="item-amount">{money(s.amount)}</span>
                  </li>
                ))}
              </ul>
            ) : (
              <p className="small faint">Nada previsto para os próximos 10 dias.</p>
            )}
          </section>
        </div>
      </div>
    </div>
  );
}
