import React from 'react';
import { Award } from 'lucide-react';

export default function LeaderboardPanel({ leaderboard, user }) {
  return (
    <section aria-label="Prediction leaderboard" className="surface-card p-4">
      <div className="flex items-start justify-between gap-2">
        <div>
          <div className="eyebrow text-emerald-400">Live Standings</div>
          <h2 className="mt-1 font-display text-lg font-bold text-white">Prediction leaderboard</h2>
        </div>
        <span className="rounded-full border border-white/10 bg-white/[0.04] px-2 py-0.5 font-mono text-[10px] font-semibold text-slate-300 tabular-nums">
          {leaderboard.length}
        </span>
      </div>

      {leaderboard.length === 0 ? (
        <div className="mt-3 rounded-xl border border-dashed border-white/12 px-3 py-6 text-center">
          <Award className="mx-auto h-5 w-5 text-slate-500" />
          <p className="mt-1.5 text-xs font-medium text-slate-300">Be the first fan to make a call.</p>
          <p className="mt-0.5 text-[11px] text-slate-500">Pick the next over bucket to claim #1.</p>
        </div>
      ) : (
        <ul className="mt-3 space-y-1.5">
          {leaderboard.slice(0, 8).map((entry) => {
            const isMe = user && entry.userId === user.id;
            const rankCls =
              entry.rank === 1
                ? 'bg-amber-400 text-slate-950'
                : entry.rank === 2
                ? 'bg-slate-200 text-slate-950'
                : entry.rank === 3
                ? 'bg-amber-700 text-white'
                : 'bg-slate-800 text-slate-200';
            return (
              <li
                key={entry.userId}
                className={`flex items-center justify-between rounded-xl border px-3 py-2 text-xs transition ${
                  isMe
                    ? 'border-emerald-400/40 bg-emerald-500/10'
                    : 'border-white/[0.06] bg-white/[0.025]'
                }`}
              >
                <div className="flex min-w-0 items-center gap-2.5">
                  <span className={`inline-flex h-5 w-5 shrink-0 items-center justify-center rounded-full font-mono text-[10px] font-extrabold ${rankCls}`}>
                    {entry.rank}
                  </span>
                  <div className="min-w-0">
                    <p className="truncate font-semibold text-white">
                      {entry.name} {isMe && <span className="text-[10px] text-emerald-400">(you)</span>}
                    </p>
                    <p className="font-mono text-[10px] text-slate-400">
                      {entry.exactHits} exact · {entry.closeHits} close
                    </p>
                  </div>
                </div>
                <span className="font-mono text-sm font-bold text-emerald-400 tabular-nums">
                  {entry.points}
                  <span className="ml-0.5 text-[10px] font-normal text-slate-400">pts</span>
                </span>
              </li>
            );
          })}
        </ul>
      )}
    </section>
  );
}
