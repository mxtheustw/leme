import { api } from "@/lib/api";
import { requireUser } from "@/lib/auth";
import type { Item } from "@/lib/types";
import { Icon } from "@/components/Icon";
import { SubmitButton } from "@/components/SubmitButton";
import { Toast } from "@/components/Toast";
import { addItem, logout, removeItem, saveTelegram, syncNow } from "../../actions";

function when(d: string | null) {
  if (!d) return "nunca sincronizado";
  return new Intl.DateTimeFormat("pt-BR", { dateStyle: "short", timeStyle: "short", timeZone: "America/Sao_Paulo" }).format(new Date(d));
}

export default async function Settings({ searchParams }: { searchParams: Promise<{ ok?: string; erro?: string }> }) {
  const user = await requireUser();
  const { ok, erro } = await searchParams;
  const list = await api<Item[]>("/api/items");
  const initials = user.name.split(" ").map((p) => p[0]).slice(0, 2).join("").toUpperCase();

  return (
    <div className="stack">
      <div className="page-head">
        <div>
          <div className="eyebrow">Conta, bancos e notificações</div>
          <h1>Ajustes</h1>
        </div>
      </div>

      <Toast ok={ok} error={erro} />

      <section className="card">
        <div className="row between wrap">
          <div className="row" style={{ gap: 14 }}>
            <span className="logo" style={{ width: 48, height: 48, fontWeight: 700, color: "var(--accent-ink)" }}>{initials}</span>
            <div style={{ minWidth: 0 }}>
              <div style={{ fontWeight: 600 }}>{user.name}</div>
              <div className="small muted">{user.email}</div>
            </div>
          </div>
          <form action={logout}>
            <button className="btn danger small" type="submit"><Icon name="logout" />Sair</button>
          </form>
        </div>
      </section>

      <div className="grid two" style={{ alignItems: "start" }}>
        <section className="card">
          <div className="card-head">
            <div>
              <h2>Bancos conectados</h2>
              <div className="sub">A sincronização também roda sozinha uma vez por dia</div>
            </div>
          </div>
          {list.length ? (
            <ul className="list" style={{ marginBottom: 14 }}>
              {list.map((i) => (
                <li key={i.id} className="item">
                  <span className="cat-icon sm" aria-hidden><Icon name="bank" size={17} /></span>
                  <div style={{ minWidth: 0 }}>
                    <div className="item-title">{i.label ?? "Conexão"}</div>
                    <div className="item-meta">
                      {i.lastError ? <span className="tag bad">erro</span> : <span className="tag good">ok</span>}
                      <span>{when(i.lastSyncAt)}</span>
                    </div>
                    <div className="item-meta"><code>{i.id}</code></div>
                    {i.lastError && <div className="tiny error" style={{ marginTop: 4 }}>{i.lastError}</div>}
                  </div>
                  {!user.demo && (
                    <form action={removeItem}>
                      <input type="hidden" name="itemId" value={i.id} />
                      <button className="btn ghost icon" type="submit" aria-label={`Remover ${i.label ?? "conexão"}`} title="Remover">
                        <Icon name="trash" />
                      </button>
                    </form>
                  )}
                </li>
              ))}
            </ul>
          ) : (
            <div className="empty">
              <span className="icon-bubble"><Icon name="bank" /></span>
              Nenhum banco conectado ainda.
            </div>
          )}
          {user.demo ? (
            <p className="small muted">Na demonstração as conexões são fictícias e não sincronizam com bancos de verdade.</p>
          ) : (
            <form action={syncNow}>
              <SubmitButton className="btn block" pendingText="Sincronizando… pode levar 1 minuto">
                <Icon name="refresh" />Sincronizar agora
              </SubmitButton>
            </form>
          )}
        </section>

        {user.demo ? (
          <section className="card">
            <div className="card-head">
              <div className="row">
                <span className="icon-bubble"><Icon name="info" /></span>
                <h2>Sobre a demonstração</h2>
              </div>
            </div>
            <p className="small muted">
              Todos os valores desta conta são fictícios e são refeitos todo dia. Com uma conta de verdade, o Leme lê
              seus bancos via Open Finance (Pluggy), categoriza os gastos com IA, detecta assinaturas e avisa quando algo
              foge do normal. Você pode testar à vontade: trocar categorias, marcar alertas como lidos e perguntar ao assistente.
            </p>
          </section>
        ) : (
        <>
        <section className="card">
          <div className="card-head">
            <h2>Adicionar banco</h2>
          </div>
          <ol className="steps">
            <li><span>Conecte o banco no <a href="https://meu.pluggy.ai" target="_blank" rel="noreferrer">Meu Pluggy</a>.</span></li>
            <li><span>Autorize-o na aplicação do <a href="https://dashboard.pluggy.ai" target="_blank" rel="noreferrer">dashboard da Pluggy</a>.</span></li>
            <li><span>Cole abaixo o ID do item gerado. Repita para cada banco.</span></li>
          </ol>
          <form action={addItem} className="stack" style={{ gap: 10 }}>
            <input name="itemId" placeholder="ID do item (ex.: 1a2b3c4d-…)" required />
            <input name="label" placeholder="Apelido (ex.: Nubank)" />
            <SubmitButton pendingText="Verificando…"><Icon name="plus" />Adicionar banco</SubmitButton>
          </form>
        </section>

        <section className="card">
          <div className="card-head">
            <div className="row">
              <span className="icon-bubble"><Icon name="telegram" /></span>
              <h2>Alertas no Telegram</h2>
            </div>
            <span className="tag">opcional</span>
          </div>
          <p className="small muted" style={{ marginBottom: 12 }}>
            Mande uma mensagem para o seu bot e descubra seu chat ID (por exemplo, com o @userinfobot).
            O envio pelo Telegram ainda vai ser ligado no backend; por enquanto o chat ID só fica salvo.
          </p>
          <form action={saveTelegram} className="row">
            <input name="chatId" placeholder="Seu chat ID" defaultValue={user.telegramChatId ?? ""} style={{ flex: 1 }} />
            <SubmitButton className="btn ghost" pendingText="Salvando…">Salvar</SubmitButton>
          </form>
        </section>
        </>
        )}

        <section className="card">
          <div className="card-head">
            <div className="row">
              <span className="icon-bubble"><Icon name="phone" /></span>
              <h2>Instalar no celular</h2>
            </div>
          </div>
          <ul className="list small muted" style={{ display: "grid", gap: 8 }}>
            <li><b style={{ color: "var(--text)" }}>iPhone:</b> no Safari, toque em Compartilhar → Adicionar à Tela de Início.</li>
            <li><b style={{ color: "var(--text)" }}>Android:</b> no Chrome, toque no menu ⋮ → Instalar app.</li>
          </ul>
        </section>
      </div>
    </div>
  );
}
