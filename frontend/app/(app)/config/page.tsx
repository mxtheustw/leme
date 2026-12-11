import { requireUser } from "@/lib/auth";
import { items } from "@/lib/queries";
import { SubmitButton } from "@/components/SubmitButton";
import { addItem, logout, removeItem, saveTelegram, syncNow } from "../../actions";

function when(d: Date | null) {
  if (!d) return "nunca";
  return new Intl.DateTimeFormat("pt-BR", { dateStyle: "short", timeStyle: "short", timeZone: "America/Sao_Paulo" }).format(d);
}

export default async function Settings({ searchParams }: { searchParams: Promise<{ ok?: string; erro?: string }> }) {
  const user = await requireUser();
  const { ok, erro } = await searchParams;
  const list = await items(user.id);
  const telegramOn = Boolean(process.env.TELEGRAM_BOT_TOKEN);

  return (
    <div className="stack">
      <div className="header">
        <div>
          <h1>Ajustes</h1>
          <p className="muted" style={{ margin: 0 }}>{user.name} · {user.email}</p>
        </div>
        <form action={logout}>
          <button className="btn ghost small" type="submit">Sair</button>
        </form>
      </div>

      {ok && <div className="notice">{ok}</div>}
      {erro && <div className="notice error">{erro}</div>}

      <div className="card">
        <div className="row between wrap">
          <h2>Bancos conectados</h2>
          <form action={syncNow}>
            <SubmitButton pendingText="Sincronizando… (pode levar 1 min)">Sincronizar agora</SubmitButton>
          </form>
        </div>
        {list.length ? (
          <ul className="tx-list">
            {list.map((i) => (
              <li key={i.id} className="tx" style={{ gridTemplateColumns: "1fr auto" }}>
                <div style={{ minWidth: 0 }}>
                  <div className="tx-desc">{i.label ?? "Conexão"}</div>
                  <div className="tx-meta">
                    <code>{i.id}</code> · última sincronização: {when(i.last_sync_at)}
                  </div>
                  {i.last_error && <div className="small error">{i.last_error}</div>}
                </div>
                <form action={removeItem}>
                  <input type="hidden" name="itemId" value={i.id} />
                  <button className="btn ghost small" type="submit">Remover</button>
                </form>
              </li>
            ))}
          </ul>
        ) : (
          <p className="muted small">Nenhum banco conectado ainda.</p>
        )}
      </div>

      <div className="card">
        <h2>Adicionar banco</h2>
        <p className="small muted" style={{ marginTop: 0 }}>
          Conecte o banco no <a href="https://meu.pluggy.ai" target="_blank" rel="noreferrer"><u>Meu Pluggy</u></a>, autorize-o na
          aplicação de demonstração do <a href="https://dashboard.pluggy.ai" target="_blank" rel="noreferrer"><u>dashboard da Pluggy</u></a> e
          cole aqui o ID do item gerado. Repita para cada banco.
        </p>
        <form action={addItem} className="row wrap">
          <input name="itemId" placeholder="ID do item (ex.: 1a2b3c4d-...)" required style={{ flex: 2, minWidth: 220 }} />
          <input name="label" placeholder="Apelido (ex.: Nubank)" style={{ flex: 1, minWidth: 140 }} />
          <SubmitButton pendingText="Verificando…">Adicionar</SubmitButton>
        </form>
      </div>

      <div className="card">
        <h2>Alertas no Telegram (opcional)</h2>
        {telegramOn ? (
          <>
            <p className="small muted" style={{ marginTop: 0 }}>
              Mande qualquer mensagem para o seu bot, depois descubra seu chat ID (por exemplo, falando com o @userinfobot) e cole aqui.
            </p>
            <form action={saveTelegram} className="row wrap">
              <input name="chatId" placeholder="Seu chat ID" defaultValue={user.telegram_chat_id ?? ""} />
              <button className="btn" type="submit">Salvar</button>
            </form>
          </>
        ) : (
          <p className="small muted" style={{ margin: 0 }}>Configure TELEGRAM_BOT_TOKEN nas variáveis de ambiente para ativar.</p>
        )}
      </div>

      <div className="card">
        <h2>Instalar no celular</h2>
        <p className="small muted" style={{ margin: 0 }}>
          iPhone: abra no Safari → Compartilhar → <b>Adicionar à Tela de Início</b>. Android: no Chrome → menu ⋮ → <b>Instalar app</b>.
        </p>
      </div>
    </div>
  );
}
