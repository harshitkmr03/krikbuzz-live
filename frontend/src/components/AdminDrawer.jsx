import React, { useState } from 'react';
import { Pause, Play, RotateCcw, Shield, X, Zap } from 'lucide-react';
import { api } from '../api.js';

export default function AdminDrawer({ matchId, onClose }) {
  const [busy, setBusy] = useState(false);
  const [paused, setPaused] = useState(false);
  const [status, setStatus] = useState('');

  async function trigger(body, label) {
    setBusy(true);
    setStatus('');
    try {
      const res = await api.simulateBall(matchId, body);
      setStatus(res.seq ? `Recorded ball #${res.seq} (${label})` : `Action completed: ${label}`);
    } catch (err) {
      setStatus(`Error: ${err.message}`);
    } finally {
      setBusy(false);
    }
  }

  async function togglePause() {
    setBusy(true);
    try {
      const next = !paused;
      await api.togglePause(matchId, next);
      setPaused(next);
      setStatus(next ? 'Auto-simulator paused.' : 'Auto-simulator resumed.');
    } catch (err) {
      setStatus(`Error: ${err.message}`);
    } finally {
      setBusy(false);
    }
  }

  return (
    <div
      className="fixed inset-0 z-50 flex items-end justify-center bg-black/70 p-3 backdrop-blur-sm sm:items-center"
      role="dialog"
      aria-modal="true"
      aria-label="Admin match controls"
      onClick={onClose}
    >
      <div
        className="w-full max-w-md rounded-2xl border border-amber-500/35 bg-[#0B1120] p-5 shadow-2xl"
        onClick={(e) => e.stopPropagation()}
      >
        <div className="flex items-center justify-between">
          <h2 className="flex items-center gap-2 text-base font-extrabold text-amber-300">
            <Shield className="h-4 w-4" />
            Admin Simulator Controls
          </h2>
          <button
            type="button"
            onClick={onClose}
            aria-label="Close admin panel"
            className="inline-flex h-8 w-8 items-center justify-center rounded-lg border border-white/10 bg-white/5 text-slate-300"
          >
            <X className="h-4 w-4" />
          </button>
        </div>
        <p className="mt-1 text-xs text-slate-400">
          Server-enforced RBAC: only <code className="text-amber-200">admin</code> tokens can call <code className="text-slate-300">POST /api/matches/{matchId}/simulate</code>.
        </p>

        <div className="mt-4 grid grid-cols-3 gap-2">
          {[
            { label: 'Dot (0)', body: { runs: 0 }, cls: 'bg-slate-800 text-slate-200' },
            { label: 'Single (1)', body: { runs: 1 }, cls: 'bg-emerald-500/20 text-emerald-200' },
            { label: 'Double (2)', body: { runs: 2 }, cls: 'bg-emerald-500/20 text-emerald-200' },
            { label: 'FOUR (4)', body: { runs: 4 }, cls: 'bg-amber-500/25 text-amber-200' },
            { label: 'SIX (6)', body: { runs: 6 }, cls: 'bg-violet-500/25 text-violet-200' },
            { label: 'WICKET!', body: { wicket: true, wicketType: 'bowled' }, cls: 'bg-rose-500/30 text-rose-200' },
            { label: 'Wide', body: { extraType: 'wide', runs: 0 }, cls: 'bg-sky-500/20 text-sky-200' },
            { label: 'No Ball', body: { extraType: 'noball', runs: 1 }, cls: 'bg-sky-500/20 text-sky-200' },
            { label: 'Random', body: {}, cls: 'bg-white/10 text-white' },
          ].map((btn) => (
            <button
              key={btn.label}
              type="button"
              disabled={busy}
              onClick={() => trigger(btn.body, btn.label)}
              className={`inline-flex items-center justify-center gap-1 rounded-xl border border-white/10 py-2.5 text-xs font-bold transition hover:brightness-125 disabled:opacity-50 ${btn.cls}`}
            >
              <Zap className="h-3 w-3" />
              {btn.label}
            </button>
          ))}
        </div>

        <div className="mt-3 grid grid-cols-2 gap-2">
          <button
            type="button"
            disabled={busy}
            onClick={togglePause}
            className="inline-flex items-center justify-center gap-1.5 rounded-xl border border-white/10 bg-white/5 py-2 text-xs font-semibold text-white hover:bg-white/10"
          >
            {paused ? <Play className="h-3.5 w-3.5 text-emerald-400" /> : <Pause className="h-3.5 w-3.5 text-amber-400" />}
            {paused ? 'Resume Auto' : 'Pause Auto'}
          </button>
          <button
            type="button"
            disabled={busy}
            onClick={() => trigger({ action: 'reset' }, 'Reset match')}
            className="inline-flex items-center justify-center gap-1.5 rounded-xl border border-rose-500/30 bg-rose-500/15 py-2 text-xs font-semibold text-rose-200 hover:bg-rose-500/25"
          >
            <RotateCcw className="h-3.5 w-3.5" />
            Reset Match
          </button>
        </div>

        {status && (
          <p className="mt-3 rounded-lg bg-white/5 px-3 py-1.5 text-center font-mono text-[11px] text-emerald-300">
            {status}
          </p>
        )}
      </div>
    </div>
  );
}
