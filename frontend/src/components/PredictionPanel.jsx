import React, { useState } from 'react';
import { CheckCircle2, Lock } from 'lucide-react';
import { api } from '../api.js';

const BUCKETS = [
  { id: '0-5', label: '0–5', hint: 'safe' },
  { id: '6-10', label: '6–10', hint: 'balanced' },
  { id: '11+', label: '11+', hint: 'carnage' },
];

export default function PredictionPanel({
  match,
  user,
  myPredictions,
  onPredicted,
  onRequireAuth,
}) {
  const [selectedBucket, setSelectedBucket] = useState('6-10');
  const [submitting, setSubmitting] = useState(false);
  const [feedback, setFeedback] = useState(null);

  const targetInnings = match?.currentInnings || 1;
  const targetOver = match?.nextPredictableOver || 1;
  const currentCycle = match?.cycleNumber || 1;
  const alreadyPredicted = myPredictions.some(
    (p) => (p.cycleNumber || 1) === currentCycle && p.innings === targetInnings && p.over === targetOver
  );
  const overLocked = match
    ? match.status === 'COMPLETED' ||
      (match.legalBalls >= (targetOver - 1) * 6 &&
        match.legalBalls > 0 &&
        targetOver <= Math.floor(match.legalBalls / 6) + 1)
    : false;

  async function handleSubmit(e) {
    e.preventDefault();
    if (!user) {
      onRequireAuth();
      return;
    }
    setSubmitting(true);
    setFeedback(null);
    try {
      const created = await api.submitPrediction(match.id, targetInnings, targetOver, selectedBucket);
      setFeedback({ type: 'ok', text: `Locked ${selectedBucket} for Inn ${targetInnings}, Ov ${targetOver}!` });
      onPredicted?.(created);
    } catch (err) {
      setFeedback({ type: 'err', text: err.message });
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <section aria-label="Prediction market" className="surface-card p-4">
      <div className="eyebrow text-amber-400">Prediction Market</div>
      <div className="mt-1 flex items-center justify-between gap-2">
        <h2 className="font-display text-lg font-bold text-white">Call over {targetOver}</h2>
        <span className="shrink-0 whitespace-nowrap rounded-full border border-emerald-500/30 bg-emerald-500/10 px-2 py-0.5 font-mono text-[10px] font-bold text-emerald-300 tabular-nums">
          Inn {targetInnings}
        </span>
      </div>
      <p className="mt-1 text-xs leading-relaxed text-slate-400">
        Lock one bucket before the first ball. Exact hit earns <strong className="text-slate-200">10 pts</strong>, adjacent earns <strong className="text-slate-200">3</strong>.
      </p>

      <form onSubmit={handleSubmit} className="mt-3.5 space-y-3">
        <div className="grid grid-cols-3 gap-2" role="radiogroup" aria-label="Runs bucket">
          {BUCKETS.map((b) => {
            const active = selectedBucket === b.id;
            const disabled = alreadyPredicted || overLocked;
            return (
              <button
                key={b.id}
                type="button"
                role="radio"
                aria-checked={active}
                disabled={disabled}
                onClick={() => setSelectedBucket(b.id)}
                className={`rounded-xl border px-2 py-2.5 text-center transition ${
                  active && !disabled
                    ? 'border-amber-400 bg-amber-500/20 text-white'
                    : disabled
                    ? 'cursor-not-allowed border-white/10 bg-white/[0.03] text-slate-300'
                    : 'border-white/12 bg-white/[0.04] text-slate-200 hover:border-white/25 hover:bg-white/[0.07]'
                }`}
              >
                <div className="font-mono text-xs font-bold">{b.label}</div>
                <div className={`mt-0.5 text-[10px] ${disabled ? 'text-slate-400' : 'text-slate-400'}`}>
                  {b.hint}
                </div>
              </button>
            );
          })}
        </div>

        {/* High-contrast accessible status strip */}
        {overLocked && !alreadyPredicted && (
          <div className="flex items-center gap-2 rounded-lg border border-rose-500/35 bg-rose-500/10 px-2.5 py-2 font-mono text-[10px] font-semibold tracking-wider text-rose-200 uppercase">
            <Lock className="h-3.5 w-3.5 shrink-0" />
            <span>Over in progress · opens at boundary</span>
          </div>
        )}

        <button
          type="submit"
          disabled={submitting || alreadyPredicted || overLocked}
          className="inline-flex w-full items-center justify-center gap-1.5 rounded-xl bg-amber-400 px-3 py-2.5 text-xs font-bold text-slate-950 transition hover:bg-amber-300 disabled:cursor-not-allowed disabled:bg-slate-800 disabled:text-slate-300"
        >
          {alreadyPredicted ? (
            <>
              <CheckCircle2 className="h-3.5 w-3.5 text-emerald-400" />
              Prediction locked for Over {targetOver}
            </>
          ) : overLocked ? (
            'Waiting for next over'
          ) : !user ? (
            'Sign in to predict'
          ) : submitting ? (
            'Locking prediction…'
          ) : (
            `Lock ${selectedBucket} for Over ${targetOver}`
          )}
        </button>

        {feedback && (
          <p
            role="status"
            className={`rounded-lg px-2.5 py-1.5 text-[11px] font-medium ${
              feedback.type === 'ok'
                ? 'border border-emerald-500/35 bg-emerald-500/10 text-emerald-200'
                : 'border border-rose-500/35 bg-rose-500/10 text-rose-200'
            }`}
          >
            {feedback.text}
          </p>
        )}
      </form>

      {/* Rule footer — crisp readable contrast */}
      <div className="mt-3.5 flex items-center justify-between border-t border-white/[0.08] pt-2.5 font-mono text-[9px] font-semibold tracking-wider text-slate-400 uppercase">
        <span>10 Exact</span>
        <span>3 Adjacent</span>
        <span>1 Per Fan</span>
      </div>

      {/* Personal picks history */}
      {myPredictions.length > 0 && (
        <div className="mt-3 space-y-1.5 border-t border-white/[0.08] pt-3">
          {myPredictions.slice(0, 4).map((p) => (
            <div
              key={p.id}
              className="flex items-center justify-between rounded-lg bg-white/[0.04] px-2.5 py-1.5 text-[11px]"
            >
              <span className="font-mono text-slate-300">
                Inn {p.innings} Ov {p.over} · <strong className="text-white">{p.bucket}</strong>
              </span>
              {p.scored ? (
                <span
                  className={`rounded-full px-2 py-0.5 font-mono text-[10px] font-bold ${
                    p.points === 10
                      ? 'bg-emerald-500/20 text-emerald-300'
                      : p.points === 3
                      ? 'bg-amber-500/20 text-amber-300'
                      : 'bg-slate-800 text-slate-300'
                  }`}
                >
                  {p.actualRuns}r → +{p.points}
                </span>
              ) : (
                <span className="rounded-full bg-sky-500/15 px-2 py-0.5 text-[10px] font-semibold text-sky-300">
                  Pending
                </span>
              )}
            </div>
          ))}
        </div>
      )}
    </section>
  );
}
