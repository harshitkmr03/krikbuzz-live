import React from 'react';
import { Zap } from 'lucide-react';

function overChipClass(code) {
  if (!code) return 'border-white/10 bg-white/5 text-slate-300';
  if (code === 'W') return 'border-rose-500/60 bg-rose-500/20 text-rose-200';
  if (code === '6') return 'border-fuchsia-400/60 bg-fuchsia-500/20 text-fuchsia-200';
  if (code === '4') return 'border-sky-400/60 bg-sky-500/20 text-sky-200';
  if (code.includes('WD') || code.includes('NB')) return 'border-amber-400/50 bg-amber-500/15 text-amber-200';
  if (code === '0') return 'border-white/10 bg-slate-800/80 text-slate-400';
  return 'border-emerald-400/50 bg-emerald-500/15 text-emerald-200';
}

export default function HeroScoreboard({
  match,
  wsStatus,
  latencyMs,
  lastSeq,
  isOffline,
  flashEvent,
}) {
  if (!match) {
    return (
      <section className="surface-card h-56 animate-pulse p-5" aria-busy="true" />
    );
  }

  const isInn2 = match.currentInnings === 2;
  const battingShort = match.battingTeam === match.teamA ? match.teamAShort : match.teamBShort;
  const bowlingShort = match.battingTeam === match.teamA ? match.teamBShort : match.teamAShort;

  const latencyValue = (() => {
    if (isOffline || wsStatus === 'offline') return { text: 'offline', cls: 'text-rose-300' };
    if (wsStatus === 'simulating_drop') return { text: 'dropped', cls: 'text-amber-300' };
    if (wsStatus === 'replaying') return { text: 'replaying', cls: 'text-sky-300' };
    if (latencyMs != null) return { text: `${latencyMs} ms`, cls: 'text-emerald-300' };
    return { text: 'syncing', cls: 'text-slate-300' };
  })();

  const inn1FinalText = isInn2 && match.targetRuns != null
    ? `${match.targetRuns - 1} (${match.oversLimit})`
    : '—';

  return (
    <section
      aria-label="Live match scoreboard"
      className="relative overflow-hidden rounded-2xl border border-white/10 bg-[#0D1219] shadow-[0_20px_60px_-20px_rgba(0,0,0,0.8)]"
    >
      {/* Split stadium floodlight night photograph blended smoothly into the right half */}
      <div className="pointer-events-none absolute inset-y-0 right-0 w-full sm:w-[66%] md:w-[58%]">
        <img
          src="/stadium-hero.svg"
          alt=""
          aria-hidden="true"
          className="stadium-mask h-full w-full object-cover object-center opacity-95"
        />
        <div className="absolute inset-0 bg-gradient-to-r from-[#0D1219] via-[#0D1219]/45 to-transparent" />
        <div className="absolute inset-0 bg-gradient-to-t from-[#0D1219] via-transparent to-[#0D1219]/25" />
      </div>

      {/* Foreground content */}
      <div className="relative z-10 p-4 sm:p-6">
        {/* Top Row: Eyebrow + Match Title | Frosted Latency Box */}
        <div className="flex flex-wrap items-start justify-between gap-3">
          <div className="min-w-0">
            <div className="eyebrow flex flex-wrap items-center gap-2 text-emerald-400">
              <span>{match.format} Blitz</span>
              <span className="text-slate-600">·</span>
              <span className="text-slate-300">{match.venue}</span>
            </div>
            <h1 className="mt-1 font-display text-lg font-extrabold tracking-tight text-white sm:text-2xl">
              {match.title}
            </h1>
          </div>

          <div className="rounded-xl border border-white/15 bg-slate-950/60 px-3 py-1.5 text-right backdrop-blur-md">
            <div className="eyebrow text-[9px] text-slate-400">Feed Latency</div>
            <div className={`font-mono text-xs font-bold tabular-nums sm:text-sm ${latencyValue.cls}`}>
              {latencyValue.text}
            </div>
          </div>
        </div>

        {/* Center Matchup Row */}
        <div
          className="mt-5 grid grid-cols-1 items-center gap-4 sm:grid-cols-[1fr_auto_1fr]"
          aria-live="polite"
          aria-atomic="true"
        >
          {/* Batting Team Hero Score */}
          <div>
            <div className="eyebrow text-slate-300">{battingShort} · {match.battingTeam}</div>
            <div className="mt-1 font-display text-4xl font-extrabold tracking-tight text-white tabular-nums sm:text-5xl">
              {match.score}
              <span className="text-slate-400">/</span>
              {match.wickets}
            </div>
          </div>

          {/* Center Innings Divider */}
          <div className="hidden text-center sm:block">
            <div className="eyebrow text-slate-400">
              {match.status === 'COMPLETED' ? 'Final' : `${match.currentInnings === 1 ? '1st' : '2nd'} Innings`}
            </div>
            <div className="mt-0.5 font-mono text-xs font-semibold text-slate-500">VS</div>
          </div>

          {/* Opposite / Target Team */}
          <div className="sm:text-right">
            <div className="eyebrow text-slate-300">{bowlingShort} · {match.bowlingTeam}</div>
            <div className="mt-1 font-display text-2xl font-bold tracking-tight text-slate-200 tabular-nums sm:text-3xl">
              {inn1FinalText}
            </div>
            {match.targetRuns != null && match.status !== 'COMPLETED' && (
              <div className="mt-0.5 font-mono text-[11px] font-semibold text-amber-300">
                Need {match.runsNeeded} off {match.ballsRemaining}b
              </div>
            )}
            {match.resultText && (
              <div className="mt-0.5 font-mono text-[11px] font-bold text-emerald-300">
                {match.resultText}
              </div>
            )}
          </div>
        </div>

        {/* Hairline 4-Column Telemetry Strip */}
        <div className="mt-5 grid grid-cols-3 gap-3 border-t border-b border-white/[0.08] py-3 sm:grid-cols-4 sm:gap-5">
          <div>
            <div className="eyebrow text-[9px] text-slate-400">Overs</div>
            <div className="mt-0.5 font-mono text-base font-bold text-white tabular-nums sm:text-lg">
              {match.overs}
              <span className="text-xs font-normal text-slate-500">/{match.oversLimit}</span>
            </div>
          </div>

          <div>
            <div className="eyebrow text-[9px] text-slate-400">CRR</div>
            <div className="mt-0.5 font-mono text-base font-bold text-emerald-400 tabular-nums sm:text-lg">
              {Number(match.runRate || 0).toFixed(2)}
            </div>
          </div>

          <div>
            <div className="eyebrow text-[9px] text-slate-400">
              {match.targetRuns != null ? 'Target / RRR' : 'Target'}
            </div>
            <div className="mt-0.5 font-mono text-base font-bold text-amber-300 tabular-nums sm:text-lg">
              {match.targetRuns != null ? (
                <>
                  {match.targetRuns}
                  {match.requiredRunRate != null && (
                    <span className="ml-1.5 text-[11px] font-semibold text-amber-200/80">
                      ({Number(match.requiredRunRate).toFixed(2)})
                    </span>
                  )}
                </>
              ) : (
                <span className="text-slate-500">1st Inn</span>
              )}
            </div>
          </div>

          <div className="hidden sm:block">
            <div className="eyebrow text-[9px] text-slate-400">Last Ball</div>
            <div className="mt-0.5 font-mono text-base font-bold text-sky-400 tabular-nums sm:text-lg">
              #{lastSeq}
            </div>
          </div>
        </div>

        {/* Bottom Row: Current Over Circular Pills + Active Crease */}
        <div className="mt-3.5 flex flex-wrap items-center justify-between gap-3">
          <div className="flex flex-wrap items-center gap-2">
            <span className="eyebrow text-[10px] text-slate-400">
              Over {match.currentOver}
            </span>
            <div className="flex items-center gap-1.5" aria-label="Recent deliveries">
              {(match.recentBalls || []).slice(-6).map((code, idx) => (
                <span
                  key={`${code}-${idx}`}
                  className={`inline-flex h-6 min-w-6 items-center justify-center rounded-full border px-1.5 font-mono text-[11px] font-bold tabular-nums ${overChipClass(code)}`}
                >
                  {code}
                </span>
              ))}
            </div>
          </div>

          {(match.striker || match.bowler) && (
            <div className="flex flex-wrap items-center gap-x-4 gap-y-1 text-[11px] text-slate-300">
              {match.striker && (
                <span className="inline-flex items-center gap-1 font-mono tabular-nums">
                  <Zap className="h-3 w-3 text-emerald-400" />
                  <span className="font-sans font-semibold text-white">{match.striker.name}*</span>
                  <span className="font-bold text-emerald-300">{match.striker.runs}</span>
                  <span className="text-slate-400">({match.striker.balls})</span>
                </span>
              )}
              {match.nonStriker && (
                <span className="hidden items-center gap-1 font-mono text-slate-400 tabular-nums md:inline-flex">
                  <span className="font-sans text-slate-200">{match.nonStriker.name}</span>
                  <span>{match.nonStriker.runs}</span>
                  <span>({match.nonStriker.balls})</span>
                </span>
              )}
              {match.bowler && (
                <span className="font-mono tabular-nums">
                  <span className="font-sans text-slate-400">Bowl: </span>
                  <span className="font-sans font-semibold text-white">{match.bowler.name}</span>{' '}
                  <span className="font-bold text-sky-300">{match.bowler.wickets}/{match.bowler.runsConceded}</span>{' '}
                  <span className="text-slate-400">({match.bowler.overs})</span>
                </span>
              )}
            </div>
          )}
        </div>

        {/* Dramatic live event banner (WICKET / SIX / FOUR) */}
        {flashEvent && (
          <div
            role="alert"
            aria-live="assertive"
            className={`mt-3.5 animate-slide-in rounded-xl px-3.5 py-2 text-center font-mono text-xs font-bold tracking-wider uppercase ${
              flashEvent.kind === 'wicket'
                ? 'bg-rose-600 text-white animate-wicket'
                : flashEvent.kind === 'six'
                ? 'bg-fuchsia-600 text-white'
                : 'bg-sky-500 text-slate-950'
            }`}
          >
            {flashEvent.text}
          </div>
        )}
      </div>
    </section>
  );
}
