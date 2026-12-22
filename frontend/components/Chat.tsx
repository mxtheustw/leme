"use client";
import { useEffect, useRef, useState } from "react";
import { Icon } from "./Icon";
import { Logo } from "./Logo";

type Msg = { role: "user" | "assistant"; content: string };

const SUGGESTIONS = [
  { icon: "📊", text: "Como estou este mês?" },
  { icon: "🍔", text: "Quanto gastei com delivery nos últimos 30 dias?" },
  { icon: "📺", text: "Tenho alguma assinatura esquecida?" },
  { icon: "💡", text: "Onde posso economizar?" },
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
      <div className="chat-head">
        <div className="who">
          <Logo size={40} />
          <div>
            <h1 style={{ fontSize: "1.1rem" }}>Assistente Leme</h1>
            <div className="status">Lê suas transações para responder</div>
          </div>
        </div>
        {messages.length > 0 && (
          <button className="btn ghost small" onClick={() => setMessages([])}>
            <Icon name="newChat" />Nova conversa
          </button>
        )}
      </div>
      <div className="messages">
        {messages.length === 0 && (
          <div className="welcome">
            <Logo size={56} />
            <div>
              <h2>Oi, {firstName}! Como posso ajudar?</h2>
              <p className="muted small" style={{ marginTop: 6 }}>Pergunte qualquer coisa sobre o seu dinheiro.</p>
            </div>
            <div className="suggestions">
              {SUGGESTIONS.map((s) => (
                <button key={s.text} className="chip" onClick={() => send(s.text)}>
                  <span aria-hidden>{s.icon}</span>
                  {s.text}
                </button>
              ))}
            </div>
          </div>
        )}
        {messages.map((m, i) => (
          <div key={i} className={`msg ${m.role}`}>{m.role === "assistant" ? render(m.content) : m.content}</div>
        ))}
        {loading && (
          <div className="msg assistant typing" aria-label="Consultando suas finanças">
            <i /><i /><i />
          </div>
        )}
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
          rows={1}
          placeholder="Pergunte sobre seu dinheiro…"
          aria-label="Mensagem"
          onChange={(e) => setInput(e.target.value)}
          onKeyDown={(e) => {
            if (e.key === "Enter" && !e.shiftKey) {
              e.preventDefault();
              send(input);
            }
          }}
        />
        <button className="btn" type="submit" disabled={loading || !input.trim()} aria-label="Enviar">
          <Icon name="send" />
        </button>
      </form>
    </div>
  );
}
