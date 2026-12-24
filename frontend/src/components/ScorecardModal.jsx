import React, { useEffect, useState } from 'react';
import { Sparkles, X } from 'lucide-react';
import { api } from '../api.js';

export default function ScorecardModal({ matchId, summaries, onClose }) {
  const [data, setData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [activeInn, setActiveInn] = useState(1);

  useEffect(() => {
    let active = true;
    api.getScorecard(matchId)
      .then((res) => {
        if (!active) return;
        setData(res);
        setActiveInn(res.match?.currentInnings || 1);
      })
      .finally(() => active && setLoading(false));
    return () => { active = false; };
  }, [matchId]);

  const card = data?.innings?.find((i) => i.innings === activeInn) || data?.innings?.[0];
  const innSummary = summaries.find((s) => s.innings === activeInn);

  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center bg-black/75 p-3 backdrop-blur-sm sm:p-6"
      role="dialog"
      aria-modal="true"
      aria-label="Full match scorecard"
      onClick={onClose}
    >
      <div
        className="flex max-h-[88vh] w-full max-w-3xl flex-col overflow-hidden rounded-2xl border border-white/15 bg-[#0B1120] shadow-2xl"
        onClick={(e) => e.stopPropagation()}
      >
        <div className="flex items-center justify-between border-b border-white/10 px-4 py-3 sm:px-5">
          <div>
            <h2 className="text-base font-extrabold text-white">Full Scorecard</h2>
            <p className="text-xs text-slate-400">{data?.match?.venue} · {data?.match?.toss}</p>
          </div>
          <button
            type="button"
            onClick={onClose}
            aria-label="Close scorecard"
            className="inline-flex h-8 w-8 items-center justify-center rounded-lg border border-white/10 bg-white/5 text-slate-300 hover:bg-white/10"
          >
            <X className="h-4 w-4" />
          </button>
        </div>

        <div className="scroll-thin flex-1 overflow-y-auto p-4 sm:p-5 space-y-4">
          {loading ? (
            <div className="space-y-3">
              {[1, 2, 3].map((i) => <div key={i} className="h-14 animate-pulse rounded-xl bg-white/5" />)}
            </div>
          ) : !card ? (
            <p className="py-10 text-center text-sm text-slate-400">No deliveries recorded yet.</p>
          ) : (
            <>
              {/* Innings tabs */}
              <div className="flex gap-2">
                {data.innings.map((inn) => (
                  <button
                    key={inn.innings}
                    type="button"
                    onClick={() => setActiveInn(inn.innings)}
                    className={`rounded-xl border px-3 py-1.5 text-xs font-bold transition ${
                      activeInn === inn.innings
                        ? 'border-emerald-400 bg-emerald-500/20 text-emerald-200'
                        : 'border-white/10 bg-white/5 text-slate-300 hover:bg-white/10'
                    }`}
                  >
                    Inn {inn.innings}: {inn.battingTeam} {inn.runs}/{inn.wickets} ({inn.overs})
                  </button>
                ))}
              </div>

              {/* G2: AI Innings Summary Card with 3 Highlights */}
              {innSummary && (
                <div className="rounded-xl border border-violet-500/35 bg-violet-950/25 p-3.5">
                  <div className="flex items-center gap-1.5 text-xs font-bold text-violet-300">
                    <Sparkles className="h-4 w-4" />
                    AI Innings {innSummary.innings} Summary · 3 Highlights
                  </div>
                  <p className="mt-1 text-xs text-slate-200">{innSummary.summary}</p>
                  <ul className="mt-2 space-y-1 text-xs text-slate-300">
                    {innSummary.highlights.map((h, i) => (
                      <li key={i} className="flex gap-2">
                        <span className="shrink-0 font-mono font-bold text-emerald-400">{i + 1}.</span>
                        <span>{h}</span>
                      </li>
                    ))}
                  </ul>
                </div>
              )}

              {/* Manhattan Runs-Per-Over Chart (pure HTML/CSS, zero chart library bloat) */}
              {card.oversList && card.oversList.length > 0 && (() => {
                const maxRuns = Math.max(12, ...card.oversList.map((o) => o.runs));
                return (
                  <div className="rounded-xl border border-white/10 bg-white/[0.02] p-3.5">
                    <div className="mb-3 flex flex-wrap items-center justify-between gap-2">
                      <h3 className="font-mono text-[10px] font-bold uppercase tracking-wider text-slate-300">
                        Manhattan · Runs Per Over
                      </h3>
                      <div className="flex items-center gap-3 font-mono text-[9px] text-slate-400">
                        <span className="inline-flex items-center gap-1">
                          <span className="h-2 w-2 rounded-sm bg-emerald-400" /> 0–10 runs
                        </span>
                        <span className="inline-flex items-center gap-1">
                          <span className="h-2 w-2 rounded-sm bg-amber-400" /> 11+ runs
                        </span>
                        <span className="inline-flex items-center gap-1">
                          <span className="h-2 w-2 rounded-full bg-rose-500" /> Wicket
                        </span>
                      </div>
                    </div>

                    <div className="flex h-36 items-end justify-around gap-2 border-b border-white/10 px-2 pb-1">
                      {card.oversList.map((o) => {
                        const heightPct = Math.max(8, Math.round((o.runs / maxRuns) * 100));
                        const bigOver = o.runs >= 11;
                        return (
                          <div
                            key={o.over}
                            title={`Over ${o.over}: ${o.runs} runs, ${o.wickets} wicket(s) [${(o.pills || []).join(' ')}]`}
                            className="group flex h-full flex-1 max-w-14 flex-col items-center justify-end gap-1"
                          >
                            {/* Wicket dots */}
                            {o.wickets > 0 && (
                              <div className="flex gap-0.5">
                                {Array.from({ length: o.wickets }).map((_, wi) => (
                                  <span
                                    key={wi}
                                    className="h-2 w-2 rounded-full bg-rose-500 ring-2 ring-rose-500/30"
                                  />
                                ))}
                              </div>
                            )}
                            <span className="font-mono text-[10px] font-bold text-slate-200 tabular-nums">
                              {o.runs}
                            </span>
                            <div
                              className={`w-full rounded-t-md transition-all duration-300 group-hover:brightness-125 ${
                                bigOver
                                  ? 'bg-gradient-to-t from-amber-600/80 to-amber-400'
                                  : 'bg-gradient-to-t from-emerald-700/80 to-emerald-400'
                              }`}
                              style={{ height: `${heightPct}%` }}
                            />
                          </div>
                        );
                      })}
                    </div>

                    <div className="mt-1.5 flex justify-around gap-2 px-2">
                      {card.oversList.map((o) => (
                        <div key={o.over} className="flex-1 max-w-14 text-center font-mono text-[10px] text-slate-400">
                          Ov {o.over}
                        </div>
                      ))}
                    </div>
                  </div>
                );
              })()}

              {/* Batting table */}
              <div className="overflow-x-auto rounded-xl border border-white/10">
                <table className="w-full text-left text-xs">
                  <thead className="bg-white/5 text-[10px] uppercase tracking-wider text-slate-400">
                    <tr>
                      <th className="px-3 py-2">Batter</th>
                      <th className="px-2 py-2 text-right">R</th>
                      <th className="px-2 py-2 text-right">B</th>
                      <th className="px-2 py-2 text-right">4s</th>
                      <th className="px-2 py-2 text-right">6s</th>
                      <th className="px-3 py-2 text-right">SR</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-white/5 font-mono tabular-nums">
                    {card.batters.map((b) => (
                      <tr key={b.name} className="hover:bg-white/[0.02]">
                        <td className="px-3 py-2 font-sans">
                          <div className="font-semibold text-white">{b.name}</div>
                          <div className="text-[10px] text-slate-400">{b.dismissal}</div>
                        </td>
                        <td className="px-2 py-2 text-right font-bold text-emerald-300">{b.runs}</td>
                        <td className="px-2 py-2 text-right text-slate-300">{b.balls}</td>
                        <td className="px-2 py-2 text-right text-slate-300">{b.fours}</td>
                        <td className="px-2 py-2 text-right text-slate-300">{b.sixes}</td>
                        <td className="px-3 py-2 text-right text-slate-300">{Number(b.strikeRate).toFixed(1)}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
                <div className="flex flex-wrap justify-between gap-2 border-t border-white/10 bg-white/[0.02] px-3 py-2 text-[11px] text-slate-300">
                  <span>Extras: <strong>{card.extras}</strong> (wd {card.wides}, nb {card.noBalls}, b {card.byes}, lb {card.legByes})</span>
                  <span className="font-mono font-bold text-white">Total: {card.runs}/{card.wickets} ({card.overs} ov, RR {card.runRate})</span>
                </div>
              </div>

              {/* Bowling table */}
              <div className="overflow-x-auto rounded-xl border border-white/10">
                <table className="w-full text-left text-xs">
                  <thead className="bg-white/5 text-[10px] uppercase tracking-wider text-slate-400">
                    <tr>
                      <th className="px-3 py-2">Bowler</th>
                      <th className="px-2 py-2 text-right">O</th>
                      <th className="px-2 py-2 text-right">R</th>
                      <th className="px-2 py-2 text-right">W</th>
                      <th className="px-3 py-2 text-right">Econ</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-white/5 font-mono tabular-nums">
                    {card.bowlers.map((bw) => (
                      <tr key={bw.name}>
                        <td className="px-3 py-2 font-sans font-semibold text-white">{bw.name}</td>
                        <td className="px-2 py-2 text-right text-slate-300">{bw.overs}</td>
                        <td className="px-2 py-2 text-right text-slate-300">{bw.runsConceded}</td>
                        <td className="px-2 py-2 text-right font-bold text-sky-300">{bw.wickets}</td>
                        <td className="px-3 py-2 text-right text-slate-300">{Number(bw.economy).toFixed(2)}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>

              {/* Fall of wickets */}
              {card.fallOfWickets.length > 0 && (
                <div>
                  <h3 className="mb-1.5 text-[10px] font-bold uppercase tracking-wider text-slate-400">Fall of Wickets</h3>
                  <div className="flex flex-wrap gap-1.5">
                    {card.fallOfWickets.map((f) => (
                      <span key={f.wicketNumber} className="rounded-lg border border-rose-500/25 bg-rose-500/10 px-2.5 py-1 font-mono text-[11px] text-rose-200">
                        {f.wicketNumber}-{f.score} <span className="font-sans text-rose-300/80">({f.batter}, {f.overs})</span>
                      </span>
                    ))}
                  </div>
                </div>
              )}
            </>
          )}
        </div>
      </div>
    </div>
  );
}
