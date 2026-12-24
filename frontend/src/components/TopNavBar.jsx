import React from 'react';
import {
  Bell,
  BellRing,
  ClipboardList,
  LogOut,
  Shield,
} from 'lucide-react';

export default function TopNavBar({
  wsStatus,
  viewerCount,
  isOffline,
  user,
  pushEnabled,
  onTogglePush,
  onOpenScorecard,
  onOpenAuth,
  onLogout,
  onOpenAdmin,
}) {
  // Single authoritative connection state pill (never contradictory!)
  const pill = (() => {
    if (isOffline || wsStatus === 'offline') {
      return {
        label: 'OFFLINE',
        cls: 'border-rose-500/40 bg-rose-500/10 text-rose-300',
        dot: 'bg-rose-400',
      };
    }
    if (wsStatus === 'simulating_drop') {
      return {
        label: 'DROPPED',
        cls: 'border-amber-500/45 bg-amber-500/10 text-amber-300',
        dot: 'bg-amber-400 animate-ping',
      };
    }
    if (wsStatus === 'replaying') {
      return {
        label: 'REPLAYING',
        cls: 'border-sky-500/45 bg-sky-500/10 text-sky-300',
        dot: 'bg-sky-400 animate-pulse',
      };
    }
    if (wsStatus === 'live') {
      return {
        label: 'LIVE',
        cls: 'border-emerald-500/40 bg-emerald-500/10 text-emerald-300',
        dot: 'bg-emerald-400 animate-pulse',
      };
    }
    return {
      label: 'CONNECTING',
      cls: 'border-white/15 bg-white/5 text-slate-300',
      dot: 'bg-slate-400 animate-pulse',
    };
  })();

  return (
    <header className="sticky top-0 z-30 h-16 border-b border-white/[0.08] bg-[#0A0D12]/90 backdrop-blur-xl">
      <div className="mx-auto flex h-full max-w-7xl items-center justify-between gap-3 px-3 sm:px-5">
        {/* Left: Brand K monogram */}
        <div className="flex items-center gap-3 min-w-0">
          <div className="flex h-9 w-9 shrink-0 items-center justify-center rounded-xl bg-emerald-400 font-display text-lg font-extrabold text-slate-950 shadow-[0_0_20px_rgba(52,211,153,0.4)]">
            K
          </div>
          <div className="min-w-0 leading-tight">
            <div className="font-display text-sm font-extrabold tracking-wide text-white sm:text-[15px]">
              KRIKBUZZ <span className="text-emerald-400">LIVE</span>
            </div>
            <div className="hidden font-mono text-[9px] font-medium tracking-[0.18em] text-slate-400 uppercase sm:block">
              Match Centre / 01
            </div>
          </div>
        </div>

        {/* Center: Single clean status pill + connected fans */}
        <div className="hidden items-center gap-2.5 md:flex">
          <span
            className={`inline-flex items-center gap-1.5 rounded-full border px-2.5 py-1 font-mono text-[10px] font-semibold tracking-widest ${pill.cls}`}
          >
            <span className={`h-1.5 w-1.5 rounded-full ${pill.dot}`} />
            {pill.label}
          </span>
          <span className="font-mono text-[11px] text-slate-400 tabular-nums">
            <span className="text-emerald-400">●</span> {viewerCount} {viewerCount === 1 ? 'fan' : 'fans'} connected
          </span>
        </div>

        {/* Right: Actions */}
        <div className="flex items-center gap-2">
          {/* Compact mobile status indicator */}
          <span
            className={`inline-flex items-center gap-1 rounded-full border px-2 py-0.5 font-mono text-[9px] font-bold tracking-wider md:hidden ${pill.cls}`}
          >
            <span className={`h-1.5 w-1.5 rounded-full ${pill.dot}`} />
            {pill.label}
          </span>

          <button
            type="button"
            onClick={onTogglePush}
            title={pushEnabled ? 'Wicket alerts enabled' : 'Enable wicket alerts'}
            aria-label={pushEnabled ? 'Disable wicket push notifications' : 'Enable wicket push notifications'}
            className={`inline-flex h-8 w-8 items-center justify-center rounded-lg border transition ${
              pushEnabled
                ? 'border-emerald-500/40 bg-emerald-500/15 text-emerald-300'
                : 'border-white/10 bg-white/[0.04] text-slate-300 hover:bg-white/10'
            }`}
          >
            {pushEnabled ? <BellRing className="h-3.5 w-3.5" /> : <Bell className="h-3.5 w-3.5" />}
          </button>

          <button
            type="button"
            onClick={onOpenScorecard}
            className="inline-flex h-8 items-center gap-1.5 rounded-lg border border-white/10 bg-white/[0.04] px-2.5 text-xs font-semibold text-slate-200 transition hover:bg-white/10"
          >
            <ClipboardList className="h-3.5 w-3.5 text-emerald-400" />
            <span className="hidden sm:inline">Scorecard</span>
          </button>

          {user?.role === 'admin' && (
            <button
              type="button"
              onClick={onOpenAdmin}
              className="inline-flex h-8 items-center gap-1.5 rounded-lg border border-amber-500/40 bg-amber-500/15 px-2.5 text-xs font-semibold text-amber-200 transition hover:bg-amber-500/25"
            >
              <Shield className="h-3.5 w-3.5" />
              <span className="hidden sm:inline">Admin</span>
            </button>
          )}

          {user ? (
            <button
              type="button"
              onClick={onLogout}
              title={`Signed in as ${user.name} (${user.role}) — Click to log out`}
              className="inline-flex h-8 items-center gap-1.5 rounded-lg border border-white/10 bg-white/[0.04] px-2.5 text-xs font-medium text-slate-200 transition hover:bg-white/10"
            >
              <span className="hidden max-w-[90px] truncate sm:inline">{user.name}</span>
              <LogOut className="h-3.5 w-3.5 text-slate-400" />
            </button>
          ) : (
            <button
              type="button"
              onClick={onOpenAuth}
              className="inline-flex h-8 items-center rounded-lg bg-emerald-400 px-3.5 text-xs font-bold text-slate-950 transition hover:bg-emerald-300"
            >
              Sign in
            </button>
          )}
        </div>
      </div>
    </header>
  );
}
