import React, { useEffect, useRef, useState } from 'react';
import { AlertTriangle, ShieldAlert } from 'lucide-react';
import { api } from '../api.js';

const EMOJI_REACTIONS = [
  { emoji: '🔥', label: 'Fire!' },
  { emoji: '🏏', label: 'What a shot!' },
  { emoji: '👏', label: 'Well bowled!' },
  { emoji: '💥', label: 'Huge six!' },
  { emoji: '😱', label: 'What a moment!' },
];

export default function ChatPanel({ matchId, messages, user, onRequireAuth }) {
  const [text, setText] = useState('');
  const [sending, setSending] = useState(false);
  const [errorBanner, setErrorBanner] = useState(null);
  const [remaining, setRemaining] = useState(5);
  const endRef = useRef(null);

  useEffect(() => {
    endRef.current?.scrollIntoView({ behavior: 'smooth', block: 'nearest' });
  }, [messages.length]);

  async function sendText(raw) {
    const trimmed = raw.trim();
    if (!trimmed) return;
    if (!user) {
      onRequireAuth();
      return;
    }
    setSending(true);
    setErrorBanner(null);
    try {
      const res = await api.sendChat(matchId, trimmed);
      setText('');
      if (typeof res.remainingInWindow === 'number') {
        setRemaining(res.remainingInWindow);
      }
    } catch (err) {
      setErrorBanner({ status: err.status, text: err.message });
    } finally {
      setSending(false);
    }
  }

  return (
    <section aria-label="Live fan chat" className="surface-card flex h-[340px] flex-col p-4 lg:h-[330px]">
      <div className="flex items-start justify-between gap-2">
        <div>
          <div className="eyebrow text-sky-400">Crowd Channel</div>
          <h2 className="mt-1 font-display text-lg font-bold text-white">Fan chat</h2>
        </div>
        <span
          className="rounded-full border border-white/12 bg-white/[0.04] px-2 py-0.5 font-mono text-[10px] font-semibold text-slate-300 tabular-nums"
          title="Sliding-window rate limit: 5 messages per 10 seconds"
        >
          5 / 10s
        </span>
      </div>

      {/* Messages */}
      <div className="scroll-thin mt-3 flex-1 space-y-2 overflow-y-auto pr-1">
        {messages.length === 0 ? (
          <div className="flex h-full items-center justify-center rounded-xl border border-dashed border-white/10 text-center text-xs text-slate-400">
            Be the first fan to cheer!
          </div>
        ) : (
          messages.map((m) => {
            const isMine = user && m.userId === user.id;
            return (
              <div
                key={m.id}
                className={`rounded-xl border px-3 py-2 text-xs ${
                  isMine
                    ? 'border-emerald-400/30 bg-emerald-500/10'
                    : 'border-white/[0.07] bg-white/[0.03]'
                }`}
              >
                <div className="flex items-center gap-1.5">
                  <span className={`font-semibold ${m.userRole === 'admin' ? 'text-amber-300' : isMine ? 'text-emerald-300' : 'text-emerald-400'}`}>
                    {m.userName}
                  </span>
                  {m.userRole === 'admin' && (
                    <span className="rounded bg-amber-500/20 px-1 font-mono text-[8px] font-bold uppercase text-amber-300">
                      Admin
                    </span>
                  )}
                </div>
                <p className="mt-0.5 break-words text-slate-200">{m.text}</p>
              </div>
            );
          })
        )}
        <div ref={endRef} />
      </div>

      {/* Error banner (429 rate limit / 422 moderation) */}
      {errorBanner && (
        <div
          role="alert"
          className={`mt-2 flex items-center gap-2 rounded-lg border px-2.5 py-1.5 text-[11px] font-medium ${
            errorBanner.status === 422
              ? 'border-rose-500/40 bg-rose-500/15 text-rose-200'
              : 'border-amber-500/40 bg-amber-500/15 text-amber-200'
          }`}
        >
          {errorBanner.status === 422 ? (
            <ShieldAlert className="h-3.5 w-3.5 shrink-0" />
          ) : (
            <AlertTriangle className="h-3.5 w-3.5 shrink-0" />
          )}
          <span className="flex-1 truncate">{errorBanner.text}</span>
          <span className="font-mono text-[10px] opacity-85">{errorBanner.status}</span>
        </div>
      )}

      {/* Composer */}
      <form
        onSubmit={(e) => {
          e.preventDefault();
          sendText(text);
        }}
        className="mt-2.5 flex items-center gap-2"
      >
        <input
          type="text"
          value={text}
          onChange={(e) => setText(e.target.value)}
          placeholder={user ? `Message (${remaining} left)…` : 'Sign in to join'}
          maxLength={350}
          aria-label="Chat message"
          className="min-w-0 flex-1 rounded-xl border border-white/10 bg-[#080B10] px-3 py-2 text-xs text-white placeholder:text-slate-500"
        />
        <button
          type="submit"
          disabled={sending || (user && !text.trim())}
          className="shrink-0 rounded-xl bg-sky-400 px-3 py-2 text-xs font-bold text-slate-950 transition hover:bg-sky-300 disabled:opacity-45"
        >
          Send
        </button>
      </form>

      {/* Emoji quick-react buttons */}
      <div className="mt-2 flex items-center justify-between gap-1.5">
        {EMOJI_REACTIONS.map((item) => (
          <button
            key={item.emoji}
            type="button"
            disabled={sending}
            onClick={() => sendText(`${item.emoji} ${item.label}`)}
            title={`Send "${item.emoji} ${item.label}"`}
            aria-label={`React ${item.label}`}
            className="flex h-8 flex-1 items-center justify-center rounded-lg border border-white/10 bg-white/[0.03] text-sm transition hover:border-white/25 hover:bg-white/[0.08] disabled:opacity-40"
          >
            {item.emoji}
          </button>
        ))}
      </div>
    </section>
  );
}
