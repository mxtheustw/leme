import { api } from "@/lib/api";
import { categoryIcon } from "@/lib/categories";
import { dateBR, money } from "@/lib/format";
import type { Alert, Subscription } from "@/lib/types";
import { Icon } from "@/components/Icon";
import { SubmitButton } from "@/components/SubmitButton";
import { markAlertsRead } from "../../actions";

export default async function SubscriptionsAndAlerts() {
  const [subs, alertList] = await Promise.all([
    api<Subscription[]>("/api/subscriptions"),
    api<Alert[]>("/api/alerts?limit=50"),
  ]);
  const active = subs.filter((s) => s.active).sort((a, b) => b.amount - a.amount);
  const inactive = subs.filter((s) => !s.active);
  const monthly = active.reduce((s, x) => s + x.amount, 0);
  const unread = alertList.filter((a) => !a.read).length;

  return (
    <div className="stack">
      <div className="page-head">
        <div>
          <div className="eyebrow">O que o Leme encontrou nos seus últimos 12 meses</div>
          <h1>Alertas e assinaturas</h1>
        </div>
      </div>

      <section className="hero" aria-label="Custo das assinaturas">
        <span className="hero-label"><Icon name="repeat" size={16} /> Você paga em cobranças recorrentes</span>
        <div className="hero-value num">{money(monthly)}<span className="cents"> /mês</span></div>
        <div className="hero-split" style={{ gridTemplateColumns: "repeat(2, minmax(0, 1fr))" }}>
          <div className="hero-pill">
            <div className="k">Por ano</div>
            <div className="v num">{money(monthly * 12)}</div>
          </div>
          <div className="hero-pill">
            <div className="k">Ativas</div>
            <div className="v num">{active.length}</div>
          </div>
        </div>
      </section>

      <div className="grid two" style={{ alignItems: "start" }}>
        <section className="card">
          <div className="card-head">
            <div className="row">
              <h2>Alertas</h2>
              {unread > 0 && <span className="tag warn">{unread} {unread === 1 ? "novo" : "novos"}</span>}
            </div>
            {unread > 0 && (
              <form action={markAlertsRead}>
                <SubmitButton className="btn ghost small" pendingText="Marcando…"><Icon name="check" />Marcar como lidos</SubmitButton>
              </form>
            )}
          </div>
          {alertList.length ? (
            alertList.map((a) => (
              <div key={a.id} className={a.read ? "alert read" : "alert"}>
                <span className={a.read ? "icon-bubble" : "icon-bubble warn"}><Icon name="bell" /></span>
                <div>
                  <b>{a.title}</b>{!a.read && <span className="new-dot" aria-label="novo" />}
                  <div className="small muted">{a.body}</div>
                  <div className="when">{dateBR(a.createdAt)}</div>
                </div>
              </div>
            ))
          ) : (
            <div className="empty">
              <span className="icon-bubble"><Icon name="bell" /></span>
              Nenhum alerta por enquanto. Eles aparecem depois de cada sincronização.
            </div>
          )}
        </section>

        <div className="stack">
          <section className="card">
            <div className="card-head">
              <h2>Assinaturas ativas</h2>
            </div>
            {active.length ? (
              <ul className="list">
                {active.map((s) => {
                  const rose = s.previousAmount !== null && s.amount > s.previousAmount + 0.5;
                  return (
                    <li key={s.key} className="item">
                      <span className="cat-icon" aria-hidden>{categoryIcon(s.category ?? "Assinaturas")}</span>
                      <div style={{ minWidth: 0 }}>
                        <div className="item-title">{s.name}</div>
                        <div className="item-meta">
                          <span>próxima ~{dateBR(s.nextDate)}</span>
                          <span>· {s.count}× desde {dateBR(s.firstDate)}</span>
                          {rose && (
                            <span className="tag bad"><Icon name="trendUp" size={11} />subiu de {money(s.previousAmount!)}</span>
                          )}
                        </div>
                      </div>
                      <span className="item-amount">{money(s.amount)}<span className="tiny faint">/mês</span></span>
                    </li>
                  );
                })}
              </ul>
            ) : (
              <div className="empty">
                <span className="icon-bubble"><Icon name="repeat" /></span>
                Nenhuma cobrança mensal recorrente encontrada.
              </div>
            )}
          </section>

          {inactive.length > 0 && (
            <section className="card">
              <div className="card-head">
                <div>
                  <h2>Pararam de cobrar</h2>
                  <div className="sub">Assinaturas canceladas ou pausadas</div>
                </div>
              </div>
              <ul className="list">
                {inactive.map((s) => (
                  <li key={s.key} className="item no-icon">
                    <div style={{ minWidth: 0 }}>
                      <div className="item-title">{s.name}</div>
                      <div className="item-meta">última em {dateBR(s.lastDate)}</div>
                    </div>
                    <span className="item-amount faint">{money(s.amount)}</span>
                  </li>
                ))}
              </ul>
            </section>
          )}
        </div>
      </div>
    </div>
  );
}
