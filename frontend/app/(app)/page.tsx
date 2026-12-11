import Link from "next/link";
import { api } from "@/lib/api";
import { requireUser } from "@/lib/auth";
import { addMonths, dateBR, money, monthLabel } from "@/lib/format";
import type { Account, Overview as OverviewData } from "@/lib/types";
import { Donut, MonthBars } from "@/components/charts";
import { TxList } from "@/components/TxList";

export default async function Overview({ searchParams }: { searchParams: Promise<{ mes?: string }> }) {
  const user = await requireUser();
  const { mes } = await searchParams;
  const month = mes && /^\d{4}-\d{2}$/.test(mes) ? mes : undefined;

  // Os cálculos (mês anterior cortado no mesmo dia, próximas cobranças etc.) agora ficam na API Java.
  const [data, accounts] = await Promise.all([
    api<OverviewData>(`/api/overview${month ? `?month=${month}` : ""}`),
    api<Account[]>("/api/accounts"),
  ]);

  const bank = accounts.filter((a) => a.type === "BANK");
  const cards = accounts.filter((a) => a.type === "CREDIT");
  const delta = data.spentChangePercent;
  const firstName = user.name.split(" ")[0];
  const ym = data.month;
  const totals = data.totals;
  const upcoming = data.upcomingSubscriptions;
  const alertList = data.latestAlerts;

  if (!accounts.length) {
    return (
      <div className="stack">
        <h1>Olá, {firstName} 👋</h1>
        <div className="card notice">
          Nenhuma conta conectada ainda. Vá em <Link href="/config"><b>Ajustes</b></Link> para ligar seus bancos pelo Meu Pluggy.
        </div>
      </div>
    );
  }

  return (
    <div className="stack">
      <div className="header">
        <div>
          <h1>Olá, {firstName} 👋</h1>
          <p className="muted" style={{ margin: 0 }}>
            {data.currentMonth ? "Seu mês até agora" : `Resumo de ${monthLabel(ym)}`}
          </p>
        </div>
        <div className="row">
          <Link className="btn ghost small" href={`/?mes=${addMonths(ym, -1)}`}>‹</Link>
          <span className="small">{monthLabel(ym)}</span>
          {!data.currentMonth && <Link className="btn ghost small" href={`/?mes=${addMonths(ym, 1)}`}>›</Link>}
        </div>
      </div>

      <div className="grid three">
        <div className="card">
          <div className="stat-label">Saldo em conta</div>
          <div className="stat-value">{money(data.cash)}</div>
          <div className="small muted">{bank.length} conta(s)</div>
        </div>
        <div className="card">
          <div className="stat-label">Gastos no mês</div>
          <div className="stat-value neg">{money(totals.spent)}</div>
          {delta !== null && (
            <div className={`delta ${delta > 0 ? "neg" : "pos"}`}>
              {delta > 0 ? "▲" : "▼"} {Math.abs(Math.round(delta))}% vs. mesmo período do mês anterior
            </div>
          )}
        </div>
        <div className="card">
          <div className="stat-label">Entradas no mês</div>
          <div className="stat-value pos">{money(totals.income)}</div>
          {cards.length > 0 && <div className="small muted">Faturas em aberto: {money(data.cardBill)}</div>}
        </div>
      </div>

      {alertList.some((a) => !a.read) && (
        <div className="card">
          <div className="row between">
            <h2>O que merece sua atenção</h2>
            <Link href="/assinaturas" className="small muted">ver tudo ›</Link>
          </div>
          {alertList.filter((a) => !a.read).map((a) => (
            <div key={a.id} className="alert">
              <span className="alert-dot" />
              <div>
                <b>{a.title}</b>
                <div className="small muted">{a.body}</div>
              </div>
            </div>
          ))}
        </div>
      )}

      <div className="grid two">
        <div className="card">
          <h2>Para onde foi o dinheiro</h2>
          <Donut data={data.categories} />
        </div>
        <div className="card">
          <h2>Últimos 6 meses</h2>
          <MonthBars data={data.lastMonths} active={ym} />
          <div className="row small muted" style={{ marginTop: 8 }}>
            <span className="dot" style={{ background: "var(--income)" }} /> Entradas
            <span className="dot" style={{ background: "var(--spend)", marginLeft: 12 }} /> Gastos
          </div>
        </div>
      </div>

      <div className="grid two">
        <div className="card">
          <div className="row between">
            <h2>Últimas transações</h2>
            <Link href="/transacoes" className="small muted">ver todas ›</Link>
          </div>
          <TxList txs={data.recentTransactions} />
        </div>
        <div className="stack">
          <div className="card">
            <div className="row between">
              <h2>Próximas cobranças</h2>
              <Link href="/assinaturas" className="small muted">assinaturas ›</Link>
            </div>
            {upcoming.length ? (
              <ul className="tx-list">
                {upcoming.map((s) => (
                  <li key={s.key} className="row between" style={{ padding: "8px 0" }}>
                    <span>{s.name}</span>
                    <span className="small muted">{dateBR(s.nextDate)} · <b>{money(s.amount)}</b></span>
                  </li>
                ))}
              </ul>
            ) : (
              <p className="muted small">Nenhuma cobrança recorrente prevista para os próximos 10 dias.</p>
            )}
          </div>
          <div className="card">
            <h2>Contas</h2>
            <ul className="tx-list">
              {accounts.map((a) => (
                <li key={a.id} className="row between" style={{ padding: "8px 0" }}>
                  <span>
                    {a.name}
                    <span className="small muted"> · {a.type === "CREDIT" ? "cartão" : "conta"}</span>
                  </span>
                  <span className="tx-amount">
                    {a.type === "CREDIT" ? (
                      <>
                        {money(a.balance)}
                        {a.creditLimit ? <span className="small muted"> / {money(a.creditLimit)}</span> : null}
                      </>
                    ) : (
                      money(a.balance)
                    )}
                  </span>
                </li>
              ))}
            </ul>
          </div>
        </div>
      </div>
    </div>
  );
}
