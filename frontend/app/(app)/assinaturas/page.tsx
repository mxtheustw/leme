import { requireUser } from "@/lib/auth";
import { dateBR, money, todayISO } from "@/lib/format";
import { detectSubscriptions } from "@/lib/insights";
import { alerts } from "@/lib/queries";
import { loadTxs } from "@/lib/sync";
import { markAlertsRead } from "../../actions";

export default async function SubscriptionsAndAlerts() {
  const user = await requireUser();
  const [txs, alertList] = await Promise.all([loadTxs(user.id), alerts(user.id, 50)]);
  const today = todayISO();
  const subs = detectSubscriptions(txs, today);
  const active = subs.filter((s) => s.active);
  const inactive = subs.filter((s) => !s.active);
  const monthly = active.reduce((s, x) => s + x.amount, 0);
  const unread = alertList.filter((a) => !a.read).length;

  return (
    <div className="stack">
      <div className="header">
        <div>
          <h1>Assinaturas e alertas</h1>
          <p className="muted" style={{ margin: 0 }}>
            O que o Leme encontrou olhando seus últimos 12 meses.
          </p>
        </div>
      </div>

      <div className="grid three">
        <div className="card">
          <div className="stat-label">Cobranças recorrentes ativas</div>
          <div className="stat-value">{active.length}</div>
        </div>
        <div className="card">
          <div className="stat-label">Custo por mês</div>
          <div className="stat-value neg">{money(monthly)}</div>
        </div>
        <div className="card">
          <div className="stat-label">Custo por ano</div>
          <div className="stat-value neg">{money(monthly * 12)}</div>
        </div>
      </div>

      <div className="card">
        <div className="row between">
          <h2>Alertas {unread > 0 && <span className="small muted">({unread} novos)</span>}</h2>
          {unread > 0 && (
            <form action={markAlertsRead}>
              <button className="btn ghost small" type="submit">Marcar como lidos</button>
            </form>
          )}
        </div>
        {alertList.length ? (
          alertList.map((a) => (
            <div key={a.id} className={a.read ? "alert read" : "alert"}>
              <span className="alert-dot" />
              <div>
                <b>{a.title}</b>
                <div className="small muted">{a.body}</div>
                <div className="small muted">{dateBR(a.created_at)}</div>
              </div>
            </div>
          ))
        ) : (
          <p className="muted small">Nenhum alerta por enquanto. Eles aparecem depois de cada sincronização.</p>
        )}
      </div>

      <div className="card">
        <h2>Assinaturas ativas</h2>
        {active.length ? (
          <ul className="tx-list">
            {active.map((s) => (
              <li key={s.key} className="tx" style={{ gridTemplateColumns: "1fr auto" }}>
                <div>
                  <div className="tx-desc">{s.name}</div>
                  <div className="tx-meta">
                    {s.count} cobranças desde {dateBR(s.firstDate)} · próxima ~{dateBR(s.nextDate)}
                    {s.previousAmount && s.amount > s.previousAmount + 0.5 && (
                      <span className="neg"> · subiu de {money(s.previousAmount)}</span>
                    )}
                  </div>
                </div>
                <span className="tx-amount">{money(s.amount)}/mês</span>
              </li>
            ))}
          </ul>
        ) : (
          <p className="muted small">Nenhuma cobrança mensal recorrente encontrada.</p>
        )}
      </div>

      {inactive.length > 0 && (
        <div className="card">
          <h2>Pararam de cobrar</h2>
          <ul className="tx-list">
            {inactive.map((s) => (
              <li key={s.key} className="row between" style={{ padding: "8px 0" }}>
                <span>{s.name}</span>
                <span className="small muted">última em {dateBR(s.lastDate)} · {money(s.amount)}</span>
              </li>
            ))}
          </ul>
        </div>
      )}
    </div>
  );
}
