import React, { useCallback, useEffect, useRef, useState } from 'react';
import {
  Activity,
  MessageSquare,
  Sparkles,
  Target,
  Trophy,
  WifiOff,
} from 'lucide-react';
import { api, clearAuth, getStoredUser } from './api.js';
import { loadCachedSnapshot, saveCachedSnapshot, useMatchSocket } from './hooks/useMatchSocket.js';
import TopNavBar from './components/TopNavBar.jsx';
import HeroScoreboard from './components/HeroScoreboard.jsx';
import BallFeed from './components/BallFeed.jsx';
import PredictionPanel from './components/PredictionPanel.jsx';
import LeaderboardPanel from './components/LeaderboardPanel.jsx';
import ChatPanel from './components/ChatPanel.jsx';
import AskMatchPanel from './components/AskMatchPanel.jsx';
import ScorecardModal from './components/ScorecardModal.jsx';
import AuthModal from './components/AuthModal.jsx';
import AdminDrawer from './components/AdminDrawer.jsx';

const MATCH_ID = 'demo';
const TABS = [
  { id: 'feed', label: 'Live', icon: Activity },
  { id: 'predict', label: 'Predict', icon: Target },
  { id: 'chat', label: 'Chat', icon: MessageSquare },
  { id: 'ask', label: 'Ask AI', icon: Sparkles },
  { id: 'rank', label: 'Rank', icon: Trophy },
];

function urlBase64ToUint8Array(base64String) {
  const padding = '='.repeat((4 - (base64String.length % 4)) % 4);
  const base64 = (base64String + padding).replace(/-/g, '+').replace(/_/g, '/');
  const rawData = window.atob(base64);
  const outputArray = new Uint8Array(rawData.length);
  for (let i = 0; i < rawData.length; ++i) {
    outputArray[i] = rawData.charCodeAt(i);
  }
  return outputArray;
}

export default function App() {
  const [match, setMatch] = useState(null);
  const [balls, setBalls] = useState([]);
  const [leaderboard, setLeaderboard] = useState([]);
  const [myPredictions, setMyPredictions] = useState([]);
  const [chatMessages, setChatMessages] = useState([]);
  const [summaries, setSummaries] = useState([]);

  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [isOffline, setIsOffline] = useState(!navigator.onLine);
  const [cachedAt, setCachedAt] = useState(null);

  const [user, setUser] = useState(() => getStoredUser());
  const [activeTab, setActiveTab] = useState('feed');
  const [showScorecard, setShowScorecard] = useState(false);
  const [showAuth, setShowAuth] = useState(false);
  const [showAdmin, setShowAdmin] = useState(false);
  const [pushEnabled, setPushEnabled] = useState(false);
  const [flashEvent, setFlashEvent] = useState(null);
  const [latestLoadedSeq, setLatestLoadedSeq] = useState(0);

  const askInputRef = useRef(null);
  const flashTimerRef = useRef(null);

  const triggerFlash = useCallback((kind, text) => {
    clearTimeout(flashTimerRef.current);
    setFlashEvent({ kind, text });
    flashTimerRef.current = setTimeout(() => setFlashEvent(null), 3200);
  }, []);

  const loadInitialState = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const [matchRes, ballsRes, lbRes, chatRes, sumRes] = await Promise.all([
        api.getMatch(MATCH_ID),
        api.getBallsSince(MATCH_ID, 0),
        api.getLeaderboard(MATCH_ID),
        api.getChat(MATCH_ID),
        api.getSummaries(MATCH_ID),
      ]);

      const descBalls = [...(ballsRes.balls || [])].reverse();
      setMatch(matchRes);
      setBalls(descBalls);
      setLatestLoadedSeq(ballsRes.latestSeq || 0);
      setLeaderboard(lbRes.leaderboard || []);
      setChatMessages(chatRes.messages || []);
      setSummaries(sumRes.summaries || []);
      setIsOffline(false);
      setCachedAt(null);

      saveCachedSnapshot(MATCH_ID, {
        match: matchRes,
        balls: descBalls.slice(0, 30),
        leaderboard: lbRes.leaderboard || [],
        summaries: sumRes.summaries || [],
      });
    } catch (err) {
      const cached = loadCachedSnapshot(MATCH_ID);
      if (cached && cached.match) {
        setMatch(cached.match);
        setBalls(cached.balls || []);
        setLeaderboard(cached.leaderboard || []);
        setSummaries(cached.summaries || []);
        setCachedAt(cached.cachedAt);
        setIsOffline(true);
      } else {
        setError(err.message || 'Could not reach Krikbuzz Live server.');
      }
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadInitialState();
  }, [loadInitialState]);

  const refreshMyPredictions = useCallback(async () => {
    if (!user) {
      setMyPredictions([]);
      return;
    }
    try {
      const res = await api.getMyPredictions(MATCH_ID);
      setMyPredictions(res.predictions || []);
    } catch {
      // Non-fatal
    }
  }, [user]);

  useEffect(() => {
    refreshMyPredictions();
  }, [refreshMyPredictions]);

  useEffect(() => {
    if (match && !isOffline) {
      saveCachedSnapshot(MATCH_ID, {
        match,
        balls: balls.slice(0, 30),
        leaderboard,
        summaries,
      });
    }
  }, [match, balls, leaderboard, summaries, isOffline]);

  const handleWsBall = useCallback((msg) => {
    setIsOffline(false);
    if (msg.scoreboard) {
      setMatch(msg.scoreboard);
    }
    setBalls((prev) => {
      if (prev.some((b) => b.seq === msg.seq)) return prev;
      return [msg, ...prev].slice(0, 80);
    });

    if (msg.wicket) {
      const who = msg.dismissedBatter || msg.batter;
      triggerFlash('wicket', `WICKET! ${who} out (${msg.wicketType || 'wicket'}) · ${msg.teamScore}/${msg.teamWickets}`);
      if (pushEnabled && typeof Notification !== 'undefined' && Notification.permission === 'granted') {
        try {
          new Notification(`WICKET! ${msg.battingTeam} ${msg.teamScore}/${msg.teamWickets}`, {
            body: `${who} is out off ${msg.bowler} at ${msg.overs} ov!`,
            icon: '/icon.svg',
            tag: `local-wicket-${msg.seq}`,
          });
        } catch {
          // SW handles push
        }
      }
    } else if (msg.batRuns === 6) {
      triggerFlash('six', `MAXIMUM! ${msg.batter} smashes a SIX off ${msg.bowler}!`);
    } else if (msg.batRuns === 4) {
      triggerFlash('four', `FOUR! ${msg.batter} finds the boundary!`);
    }

    if (msg.overCompleted) {
      refreshMyPredictions();
    }
  }, [triggerFlash, pushEnabled, refreshMyPredictions]);

  const handleWsCommentary = useCallback((msg) => {
    setBalls((prev) =>
      prev.map((b) =>
        b.seq === msg.seq
          ? { ...b, commentary: msg.commentary, commentarySource: msg.source }
          : b
      )
    );
  }, []);

  const handleWsChat = useCallback((msg) => {
    if (!msg.message) return;
    setChatMessages((prev) => {
      if (prev.some((m) => m.id === msg.message.id)) return prev;
      return [...prev, msg.message].slice(-80);
    });
  }, []);

  const handleWsLeaderboard = useCallback((msg) => {
    if (Array.isArray(msg.leaderboard)) {
      setLeaderboard(msg.leaderboard);
    }
    refreshMyPredictions();
  }, [refreshMyPredictions]);

  const handleWsSummary = useCallback((msg) => {
    if (!msg.summary) return;
    setSummaries((prev) => {
      const rest = prev.filter((s) => s.innings !== msg.summary.innings);
      return [...rest, msg.summary].sort((a, b) => a.innings - b.innings);
    });
  }, []);

  const handleWsMatchReset = useCallback((msg) => {
    if (msg.scoreboard) setMatch(msg.scoreboard);
    setBalls([]);
    setSummaries([]);
    // Preserve leaderboard points across demo match cycles!
    refreshMyPredictions();
    triggerFlash('four', `Match cycle #${msg.cycleNumber || ''} started — leaderboard scores preserved!`);
  }, [triggerFlash, refreshMyPredictions]);

  const handleWsCursorReset = useCallback(() => {
    setBalls([]);
    setSummaries([]);
    loadInitialState();
  }, [loadInitialState]);

  const handleWsReplayComplete = useCallback(() => {
    api.getMatch(MATCH_ID)
      .then((fresh) => setMatch(fresh))
      .catch(() => { /* ignore transient error */ });
    refreshMyPredictions();
  }, [refreshMyPredictions]);

  const ws = useMatchSocket({
    matchId: MATCH_ID,
    initialLastSeq: latestLoadedSeq,
    onBall: handleWsBall,
    onCommentary: handleWsCommentary,
    onChat: handleWsChat,
    onLeaderboard: handleWsLeaderboard,
    onInningsSummary: handleWsSummary,
    onMatchReset: handleWsMatchReset,
    onReplayComplete: handleWsReplayComplete,
    onCursorReset: handleWsCursorReset,
  });

  useEffect(() => {
    const onKeyDown = (e) => {
      const tag = e.target?.tagName;
      if (e.key === 'Escape') {
        setShowScorecard(false);
        setShowAuth(false);
        setShowAdmin(false);
      } else if (e.key === '/' && tag !== 'INPUT' && tag !== 'TEXTAREA') {
        e.preventDefault();
        setActiveTab('ask');
        setTimeout(() => askInputRef.current?.focus(), 60);
      }
    };
    const onOnline = () => setIsOffline(false);
    const onOffline = () => setIsOffline(true);
    window.addEventListener('keydown', onKeyDown);
    window.addEventListener('online', onOnline);
    window.addEventListener('offline', onOffline);
    return () => {
      window.removeEventListener('keydown', onKeyDown);
      window.removeEventListener('online', onOnline);
      window.removeEventListener('offline', onOffline);
    };
  }, []);

  async function handleTogglePush() {
    if (pushEnabled) {
      setPushEnabled(false);
      return;
    }
    if (typeof Notification === 'undefined') {
      triggerFlash('four', 'Notifications are not supported in this browser.');
      return;
    }
    const permission = await Notification.requestPermission();
    if (permission !== 'granted') {
      triggerFlash('four', 'Notification permission denied.');
      return;
    }
    setPushEnabled(true);
    triggerFlash('four', 'Wicket alerts enabled!');

    if (user && 'serviceWorker' in navigator && 'PushManager' in window) {
      try {
        const keyRes = await api.getPushPublicKey();
        if (keyRes.publicKey) {
          const reg = await navigator.serviceWorker.ready;
          const sub = await reg.pushManager.subscribe({
            userVisibleOnly: true,
            applicationServerKey: urlBase64ToUint8Array(keyRes.publicKey),
          });
          await api.subscribePush(MATCH_ID, sub.toJSON());
        }
      } catch {
        // Local Notification fallback remains active
      }
    }
  }

  function handleLogout() {
    clearAuth();
    setUser(null);
    setMyPredictions([]);
  }

  return (
    <div className="flex min-h-screen flex-col pb-20 lg:pb-8">
      <TopNavBar
        wsStatus={ws.status}
        viewerCount={ws.viewerCount}
        isOffline={isOffline}
        user={user}
        pushEnabled={pushEnabled}
        onTogglePush={handleTogglePush}
        onOpenScorecard={() => setShowScorecard(true)}
        onOpenAuth={() => setShowAuth(true)}
        onLogout={handleLogout}
        onOpenAdmin={() => setShowAdmin(true)}
      />

      <main className="mx-auto mt-4 w-full max-w-7xl flex-1 space-y-4 px-3 sm:px-5">
        {/* Offline PWA Banner */}
        {isOffline && (
          <div role="status" className="flex items-center gap-2 rounded-xl border border-amber-400/40 bg-amber-500/12 px-3.5 py-2 text-xs text-amber-200">
            <WifiOff className="h-4 w-4 shrink-0" />
            <span>
              <strong>Offline mode:</strong> showing cached PWA scorecard
              {cachedAt ? ` (saved ${new Date(cachedAt).toLocaleTimeString()})` : ''}. Auto-resyncs via{' '}
              <code className="font-mono">?since={ws.lastSeq}</code> when online.
            </span>
          </div>
        )}

        {/* Hero Broadcast Scoreboard Card */}
        <HeroScoreboard
          match={match}
          wsStatus={ws.status}
          latencyMs={ws.latencyMs}
          lastSeq={ws.lastSeq}
          isOffline={isOffline}
          flashEvent={flashEvent}
        />

        {/* G2 Innings Summary Banner (3 Highlights) */}
        {summaries.length > 0 && (
          <div className="surface-card border-violet-500/30 bg-gradient-to-r from-violet-950/30 via-[#0F141C] to-emerald-950/20 px-4 py-3.5 sm:px-5">
            <div className="flex items-center gap-1.5 font-mono text-[10px] font-bold tracking-wider text-violet-300 uppercase">
              <Sparkles className="h-3.5 w-3.5" />
              Innings {summaries[summaries.length - 1].innings} AI Recap · 3 Highlights
            </div>
            <p className="mt-1 text-xs text-slate-200">{summaries[summaries.length - 1].summary}</p>
            <div className="mt-2.5 grid gap-2 sm:grid-cols-3">
              {summaries[summaries.length - 1].highlights.map((h, idx) => (
                <div key={idx} className="rounded-lg border border-white/[0.06] bg-white/[0.03] px-3 py-2 text-[11px] leading-snug text-slate-300">
                  <span className="mr-1.5 font-mono font-bold text-emerald-400">{idx + 1}.</span>
                  {h}
                </div>
              ))}
            </div>
          </div>
        )}

        {/* Mobile/Tablet Pill Tabs (< lg) */}
        <div className="flex gap-1.5 overflow-x-auto pb-0.5 lg:hidden" role="tablist" aria-label="Match panels">
          {TABS.map((t) => {
            const active = activeTab === t.id;
            return (
              <button
                key={t.id}
                type="button"
                role="tab"
                aria-selected={active}
                onClick={() => setActiveTab(t.id)}
                className={`shrink-0 rounded-full border px-3.5 py-1.5 font-mono text-[11px] font-bold tracking-wider uppercase transition ${
                  active
                    ? 'border-emerald-400 bg-emerald-400 text-slate-950'
                    : 'border-white/10 bg-white/[0.04] text-slate-300 hover:bg-white/10'
                }`}
              >
                {t.label}
              </button>
            );
          })}
        </div>

        {/* Desktop 3 / 6 / 3 Broadcast Workspace (sticky sidebars fix empty-column scroll gap!) */}
        <div className="hidden items-start gap-4 lg:grid lg:grid-cols-12">
          {/* Left Rail: Predictions + Leaderboard */}
          <aside className="space-y-4 lg:sticky lg:top-20 lg:col-span-3">
            <PredictionPanel
              match={match}
              user={user}
              myPredictions={myPredictions}
              onPredicted={(p) => setMyPredictions((prev) => [p, ...prev])}
              onRequireAuth={() => setShowAuth(true)}
            />
            <LeaderboardPanel leaderboard={leaderboard} user={user} />
          </aside>

          {/* Center Hero Column: Live Ball-by-Ball Commentary */}
          <div className="lg:col-span-6">
            <BallFeed
              balls={balls}
              loading={loading}
              error={error}
              wsStatus={ws.status}
              dropCountdown={ws.dropCountdown}
              replayBanner={ws.replayBanner}
              onSimulateDisconnect={ws.simulateDisconnect}
              onRetry={loadInitialState}
            />
          </div>

          {/* Right Rail: Fan Chat + Ask the Match */}
          <aside className="space-y-4 lg:sticky lg:top-20 lg:col-span-3">
            <ChatPanel
              matchId={MATCH_ID}
              messages={chatMessages}
              user={user}
              onRequireAuth={() => setShowAuth(true)}
            />
            <AskMatchPanel matchId={MATCH_ID} inputRef={askInputRef} />
          </aside>
        </div>

        {/* Mobile/Tablet Single Active Panel */}
        <div className="lg:hidden">
          {activeTab === 'feed' && (
            <BallFeed
              balls={balls}
              loading={loading}
              error={error}
              wsStatus={ws.status}
              dropCountdown={ws.dropCountdown}
              replayBanner={ws.replayBanner}
              onSimulateDisconnect={ws.simulateDisconnect}
              onRetry={loadInitialState}
            />
          )}
          {activeTab === 'predict' && (
            <PredictionPanel
              match={match}
              user={user}
              myPredictions={myPredictions}
              onPredicted={(p) => setMyPredictions((prev) => [p, ...prev])}
              onRequireAuth={() => setShowAuth(true)}
            />
          )}
          {activeTab === 'chat' && (
            <ChatPanel
              matchId={MATCH_ID}
              messages={chatMessages}
              user={user}
              onRequireAuth={() => setShowAuth(true)}
            />
          )}
          {activeTab === 'ask' && (
            <AskMatchPanel matchId={MATCH_ID} inputRef={askInputRef} />
          )}
          {activeTab === 'rank' && (
            <LeaderboardPanel leaderboard={leaderboard} user={user} />
          )}
        </div>
      </main>

      {/* Mobile Bottom Nav Bar */}
      <nav
        aria-label="Match centre navigation"
        className="safe-bottom fixed inset-x-0 bottom-0 z-30 border-t border-white/10 bg-[#080B10]/95 px-2 pt-1.5 backdrop-blur-xl lg:hidden"
      >
        <div className="mx-auto grid max-w-md grid-cols-5 gap-1">
          {TABS.map((t) => {
            const Icon = t.icon;
            const active = activeTab === t.id;
            return (
              <button
                key={t.id}
                type="button"
                aria-current={active ? 'page' : undefined}
                onClick={() => setActiveTab(t.id)}
                className={`flex flex-col items-center gap-0.5 rounded-xl py-1.5 font-mono text-[9px] font-bold tracking-wider uppercase transition ${
                  active ? 'bg-emerald-500/15 text-emerald-300' : 'text-slate-400 hover:text-slate-200'
                }`}
              >
                <Icon className="h-4 w-4" />
                <span>{t.label}</span>
              </button>
            );
          })}
        </div>
      </nav>

      {/* Modals */}
      {showScorecard && (
        <ScorecardModal
          matchId={MATCH_ID}
          summaries={summaries}
          onClose={() => setShowScorecard(false)}
        />
      )}
      {showAuth && (
        <AuthModal
          onClose={() => setShowAuth(false)}
          onAuthenticated={(u) => setUser(u)}
        />
      )}
      {showAdmin && user?.role === 'admin' && (
        <AdminDrawer
          matchId={MATCH_ID}
          onClose={() => setShowAdmin(false)}
        />
      )}
    </div>
  );
}
