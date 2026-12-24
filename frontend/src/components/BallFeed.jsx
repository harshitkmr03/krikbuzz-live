import React from 'react';
import { CheckCircle2, RefreshCw, Sparkles, WifiOff } from 'lucide-react';

function ballBadgeClass(ball) {
  if (ball.wicket) {
    return 'border-rose-500/60 bg-rose-500/20 text-rose-200';
  }
  if (ball.batRuns === 6) {
    return 'border-fuchsia-400/60 bg-fuchsia-500/20 text-fuchsia-200';
  }
  if (ball.batRuns === 4) {
    return 'border-sky-400/60 bg-sky-500/20 text-sky-200';
  }
  if (ball.extraType === 'wide' || ball.extraType === 'noball') {
    return 'border-amber-400/50 bg-amber-500/15 text-amber-200';
  }
  if (ball.runs === 0) {
    return 'border-white/10 bg-slate-800/80 text-slate-400';
  }
  return 'border-emerald-400/50 bg-emerald-500/15 text-emerald-200';
}

export default function BallFeed({
  balls,
  loading,
  error,
  wsStatus,
  dropCountdown,
  replayBanner,
  onSimulateDisconnect,
  onRetry,
}) {
  return (
    <section
      aria-label="Live ball-by-ball commentary"
      className="surface-card flex flex-col"
    >
      {/* Header */}
      <div className="flex flex-wrap items-start justify-between gap-3 border-b border-white/[0.08] px-4 py-3.5 sm:px-5">
        <div>
          <div className="eyebrow text-emerald-400">Ball-by-Ball</div>
          <div className="mt-0.5 flex flex-wrap items-center gap-2">
            <h2 className="font-display text-lg font-bold text-white">Live commentary</h2>
            <span className="rounded-full border border-amber-400/35 bg-amber-500/10 px-2 py-0.5 font-mono text-[9px] font-bold tracking-wider text-amber-300 uppercase">
              AI Grounded
            </span>
          </div>
        </div>

        <button
          type="button"
          onClick={() => onSimulateDisconnect(6)}
          disabled={wsStatus === 'simulating_drop'}
          title="Drops WebSocket for 6 seconds, then reconnects with ?since=<lastSeq> to replay missed balls in exact order"
          className="inline-flex shrink-0 items-center gap-1.5 rounded-lg border border-sky-400/35 bg-sky-500/10 px-2.5 py-1.5 font-mono text-[10px] font-semibold tracking-wide text-sky-200 transition hover:bg-sky-500/20 disabled:opacity-65"
        >
          {wsStatus === 'simulating_drop' ? (
            <>
              <WifiOff className="h-3.5 w-3.5 animate-pulse" />
              RECONNECTING {dropCountdown}s
            </>
          ) : (
            <>
              <RefreshCw className="h-3.5 w-3.5" />
              Test Reconnect
            </>
          )}
        </button>
      </div>

      {/* Live replay / drop banners */}
      {replayBanner && (
        <div
          role="status"
          aria-live="polite"
          className="mx-4 mt-3 flex items-center gap-2 rounded-xl border border-emerald-400/40 bg-emerald-500/12 px-3 py-2 text-xs font-medium text-emerald-200 animate-slide-in"
        >
          <CheckCircle2 className="h-4 w-4 shrink-0 text-emerald-400" />
          <span>
            Replayed <strong>{replayBanner.count}</strong> missed ball{replayBanner.count === 1 ? '' : 's'} in exact order (
            <span className="font-mono">#{replayBanner.fromSeq} → #{replayBanner.toSeq}</span>) before resuming live.
          </span>
        </div>
      )}

      {wsStatus === 'simulating_drop' && (
        <div className="mx-4 mt-3 flex items-center gap-2 rounded-xl border border-amber-400/40 bg-amber-500/12 px-3 py-2 font-mono text-[11px] text-amber-200 animate-slide-in">
          <WifiOff className="h-4 w-4 shrink-0" />
          <span>
            SIMULATED DROP · reconnecting in {dropCountdown}s with last seq…
          </span>
        </div>
      )}

      {/* Deliveries Stream */}
      <div className="space-y-2.5 p-3 sm:p-4">
        {loading && (
          <div className="space-y-2.5" aria-busy="true">
            {[1, 2, 3, 4, 5].map((i) => (
              <div key={i} className="h-20 animate-pulse rounded-xl bg-white/5" />
            ))}
          </div>
        )}

        {!loading && error && (
          <div className="rounded-xl border border-rose-500/30 bg-rose-500/10 p-5 text-center text-xs text-rose-200">
            <p className="font-semibold">{error}</p>
            {onRetry && (
              <button
                type="button"
                onClick={onRetry}
                className="mt-2.5 rounded-lg bg-rose-500/20 px-3 py-1 font-semibold hover:bg-rose-500/30"
              >
                Retry sync
              </button>
            )}
          </div>
        )}

        {!loading && !error && balls.length === 0 && (
          <div className="rounded-xl border border-dashed border-white/15 py-14 text-center">
            <p className="font-display text-sm font-semibold text-slate-300">Waiting for first ball…</p>
            <p className="mt-1 text-xs text-slate-500">Live deliveries appear automatically every 2.8 seconds.</p>
          </div>
        )}

        {balls.map((ball) => (
          <article
            key={`${ball.matchId}-${ball.seq}`}
            className={`animate-slide-in rounded-xl border px-3.5 py-3 transition ${
              ball.wicket
                ? 'border-rose-500/35 bg-rose-950/15'
                : ball.batRuns === 6
                ? 'border-fuchsia-500/30 bg-fuchsia-950/10'
                : ball.batRuns === 4
                ? 'border-sky-500/25 bg-sky-950/10'
                : 'border-white/[0.07] bg-white/[0.02] hover:border-white/15'
            }`}
          >
            <div className="flex items-start gap-3">
              {/* Left seq chip */}
              <div className="w-11 shrink-0 pt-0.5 font-mono text-[10px] font-semibold text-slate-400 tabular-nums">
                #{ball.seq}
                <div className="mt-0.5 text-slate-500">{ball.overs}</div>
              </div>

              {/* Right delivery body */}
              <div className="min-w-0 flex-1">
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <div className="flex flex-wrap items-center gap-2">
                    <span className="text-xs font-semibold text-slate-200">
                      {ball.bowler} <span className="font-normal text-slate-500">to</span> {ball.batter}
                    </span>
                    <span
                      className={`inline-flex h-5 min-w-5 items-center justify-center rounded-full border px-1.5 font-mono text-[10px] font-bold tabular-nums ${ballBadgeClass(ball)}`}
                    >
                      {ball.shortCode || ball.runs}
                    </span>
                  </div>
                  <span className="font-mono text-[10px] font-semibold text-slate-400 tabular-nums">
                    {ball.teamScore}/{ball.teamWickets}
                  </span>
                </div>

                {/* Commentary line */}
                <div className="mt-1.5">
                  {ball.commentary ? (
                    <p className="text-[13px] leading-relaxed text-slate-200">{ball.commentary}</p>
                  ) : (
                    <p className="flex items-center gap-1.5 text-xs italic text-slate-400">
                      <Sparkles className="h-3 w-3 animate-pulse text-emerald-400" />
                      Generating grounded AI read…
                    </p>
                  )}
                </div>

                {/* Grounding attribution */}
                <div className="mt-2 flex flex-wrap items-center gap-2 font-mono text-[9px] font-semibold tracking-wider uppercase">
                  <span className="text-emerald-400/90">
                    ● {ball.commentarySource === 'gemini' ? `Gemini verified · delivery #${ball.seq}` : `Grounded in delivery #${ball.seq}`}
                  </span>
                  {ball.overCompleted && (
                    <span className="rounded border border-white/15 bg-white/5 px-1.5 py-0.5 text-slate-300">
                      End of over {ball.over}
                    </span>
                  )}
                  {ball.inningsCompleted && (
                    <span className="rounded border border-amber-400/40 bg-amber-500/15 px-1.5 py-0.5 text-amber-200">
                      Innings {ball.innings} complete
                    </span>
                  )}
                </div>
              </div>
            </div>
          </article>
        ))}
      </div>
    </section>
  );
}
