"use client";
import { useEffect, useRef, useState } from "react";

type Msg = { role: "user" | "assistant"; content: string };

const SUGGESTIONS = [
  "Como estou este mês?",
  "Quanto gastei com delivery nos últimos 30 dias?",
  "Tenho alguma assinatura esquecida?",
  "Onde posso economizar?",
  "Compare meus gastos com o mês passado",
];


// Markdown mínimo: **negrito**
function render(text: string) {
  return text.split(/(\*\*[^*]+\*\*)/g).map((part, i) =>
    part.startsWith("**") && part.endsWith("**") ? <b key={i}>{part.slice(2, -2)}</b> : <span key={i}>{part}</span>,
  );
}

export function Chat({ firstName, userId }: { firstName: string; userId: number }) {
  const STORAGE = `leme-chat-${userId}`;
  const [messages, setMessages] = useState<Msg[]>([]);
  const [input, setInput] = useState("");
  const [loading, setLoading] = useState(false);
  const bottom = useRef<HTMLDivElement>(null);

  useEffect(() => {
    try {
      const saved = localStorage.getItem(STORAGE);
      if (saved) setMessages(JSON.parse(saved));
    } catch {}
  }, []);

  useEffect(() => {
    try {
      localStorage.setItem(STORAGE, JSON.stringify(messages.slice(-40)));
    } catch {}
    bottom.current?.scrollIntoView({ behavior: "smooth" });
  }, [messages, loading]);

  async function send(text: string) {
    const content = text.trim();
    if (!content || loading) return;
    const next: Msg[] = [...messages, { role: "user", content }];
    setMessages(next);
    setInput("");
    setLoading(true);
    try {
      const res = await fetch("/api/chat", {
        method: "POST",
        headers: { "content-type": "application/json" },
        body: JSON.stringify({ messages: next }),
      });
      const data = await res.json();
      setMessages([...next, { role: "assistant", content: data.reply ?? `Erro: ${data.error ?? res.statusText}` }]);
    } catch (e) {
      setMessages([...next, { role: "assistant", content: `Erro de conexão: ${(e as Error).message}` }]);
    } finally {
      setLoading(false);
    }
  }

  return (
    <div className="chat">
      <div className="row between">
        <h1>Conversar</h1>
        {messages.length > 0 && (
          <button className="btn ghost small" onClick={() => setMessages([])}>Nova conversa</button>
        )}
      </div>
      <div className="messages">
        {messages.length === 0 && (
          <div className="stack" style={{ marginTop: 16 }}>
            <p className="muted">Oi, {firstName}! Pergunte qualquer coisa sobre o seu dinheiro.</p>
            <div className="suggestions">
              {SUGGESTIONS.map((s) => (
                <button key={s} className="chip" onClick={() => send(s)}>{s}</button>
              ))}
            </div>
          </div>
        )}
        {messages.map((m, i) => (
          <div key={i} className={`msg ${m.role}`}>{m.role === "assistant" ? render(m.content) : m.content}</div>
        ))}
        {loading && <div className="msg assistant typing">Consultando suas finanças…</div>}
        <div ref={bottom} />
      </div>
      <form
        className="composer"
        onSubmit={(e) => {
          e.preventDefault();
          send(input);
        }}
      >
        <textarea
          value={input}
          placeholder="Ex.: quanto gastei com Uber em novembro?"
          onChange={(e) => setInput(e.target.value)}
          onKeyDown={(e) => {
            if (e.key === "Enter" && !e.shiftKey) {
              e.preventDefault();
              send(input);
            }
          }}
        />
        <button className="btn" type="submit" disabled={loading || !input.trim()}>Enviar</button>
      </form>
    </div>
  );
}
