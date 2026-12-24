import React, { useEffect, useRef, useState } from 'react';
import {
  Mic,
  MicOff,
  ShieldCheck,
  ShieldOff,
  Sparkles,
  Volume2,
  VolumeX,
} from 'lucide-react';
import { api } from '../api.js';

const SUGGESTIONS = [
  'Who is the top scorer?',
  'Top wicket taker?',
  'Current run rate?',
  'Weather in Mumbai?',
];

export default function AskMatchPanel({ matchId, inputRef }) {
  const [question, setQuestion] = useState('');
  const [asking, setAsking] = useState(false);
  const [history, setHistory] = useState([]);
  const [error, setError] = useState('');
  const [listening, setListening] = useState(false);
  const [ttsEnabled, setTtsEnabled] = useState(false);

  const recognitionRef = useRef(null);
  const endRef = useRef(null);

  const speechSupported =
    typeof window !== 'undefined' &&
    Boolean(window.SpeechRecognition || window.webkitSpeechRecognition);

  useEffect(() => {
    endRef.current?.scrollIntoView({ behavior: 'smooth', block: 'nearest' });
  }, [history.length, asking]);

  useEffect(() => {
    return () => {
      try { recognitionRef.current?.stop(); } catch { /* noop */ }
      try { window.speechSynthesis?.cancel(); } catch { /* noop */ }
    };
  }, []);

  function speak(text) {
    if (!ttsEnabled || typeof window === 'undefined' || !window.speechSynthesis) return;
    try {
      window.speechSynthesis.cancel();
      const utter = new SpeechSynthesisUtterance(text);
      utter.rate = 1.04;
      window.speechSynthesis.speak(utter);
    } catch {
      // Ignore
    }
  }

  async function submitQuestion(raw) {
    const q = raw.trim();
    if (!q) return;
    setAsking(true);
    setError('');
    setQuestion('');

    try {
      const res = await api.askMatch(matchId, q);
      setHistory((prev) => [
        ...prev,
        { id: `${Date.now()}-${Math.random()}`, question: q, ...res },
      ]);
      speak(res.answer);
    } catch (err) {
      setError(err.message);
    } finally {
      setAsking(false);
    }
  }

  function handleVoiceToggle() {
    if (!speechSupported) {
      setError('Voice input works in Chrome, Edge, or Safari.');
      return;
    }
    if (listening) {
      try { recognitionRef.current?.stop(); } catch { /* noop */ }
      setListening(false);
      return;
    }

    const SpeechRecognition = window.SpeechRecognition || window.webkitSpeechRecognition;
    const rec = new SpeechRecognition();
    rec.lang = 'en-IN';
    rec.interimResults = true;
    rec.maxAlternatives = 1;

    let finalTranscript = '';
    rec.onstart = () => { setError(''); setListening(true); };
    rec.onresult = (event) => {
      let interim = '';
      for (let i = event.resultIndex; i < event.results.length; i++) {
        const piece = event.results[i][0].transcript;
        if (event.results[i].isFinal) finalTranscript += piece;
        else interim += piece;
      }
      setQuestion((finalTranscript || interim).trim());
    };
    rec.onerror = (ev) => {
      setListening(false);
      if (ev.error !== 'no-speech') setError(`Voice error: ${ev.error}`);
    };
    rec.onend = () => {
      setListening(false);
      if (finalTranscript.trim()) submitQuestion(finalTranscript);
    };

    recognitionRef.current = rec;
    try { rec.start(); } catch { setListening(false); }
  }

  return (
    <section aria-label="Ask the match AI" className="surface-card flex h-[340px] flex-col p-4 lg:h-[310px]">
      <div className="flex items-start justify-between gap-2">
        <div>
          <div className="eyebrow text-sky-400">Grounded Copilot</div>
          <h2 className="mt-1 font-display text-lg font-bold text-white">Ask the match</h2>
        </div>
        <div className="flex items-center gap-1.5">
          <span className="rounded-full border border-white/12 bg-white/[0.04] px-2 py-0.5 font-mono text-[9px] font-bold tracking-wider text-slate-300 uppercase">
            DB Only
          </span>
          <button
            type="button"
            onClick={() => setTtsEnabled((v) => !v)}
            title={ttsEnabled ? 'Disable spoken answers' : 'Read answers aloud'}
            aria-label={ttsEnabled ? 'Disable spoken answers' : 'Enable spoken answers'}
            className={`inline-flex h-6 w-6 items-center justify-center rounded-md border transition ${
              ttsEnabled
                ? 'border-sky-400/50 bg-sky-500/20 text-sky-200'
                : 'border-white/10 bg-white/[0.04] text-slate-400 hover:bg-white/10'
            }`}
          >
            {ttsEnabled ? <Volume2 className="h-3 w-3" /> : <VolumeX className="h-3 w-3" />}
          </button>
        </div>
      </div>

      {/* History */}
      <div className="scroll-thin mt-2.5 flex-1 space-y-2.5 overflow-y-auto pr-1">
        {history.length === 0 && !asking && (
          <div className="flex h-full flex-col items-center justify-center rounded-xl border border-dashed border-white/10 px-3 text-center">
            <Sparkles className="h-5 w-5 text-sky-400/80" />
            <p className="mt-1.5 text-xs font-medium text-slate-300">Ask by text or voice</p>
            <p className="mt-0.5 text-[10px] text-slate-500">Every number is verified against stored balls.</p>
          </div>
        )}

        {history.map((item) => (
          <div key={item.id} className="space-y-1.5 animate-slide-in">
            <div className="ml-4 rounded-xl bg-white/[0.08] px-2.5 py-1.5 text-[11px] font-medium text-white">
              {item.question}
            </div>
            <div
              className={`mr-2 rounded-xl border px-2.5 py-2 text-[11px] ${
                item.refused
                  ? 'border-amber-400/35 bg-amber-950/25 text-amber-100'
                  : 'border-emerald-400/25 bg-emerald-950/20 text-slate-100'
              }`}
            >
              <p className="leading-relaxed">{item.answer}</p>
              <div className="mt-1.5 flex flex-wrap items-center gap-1.5 font-mono text-[8.5px] font-bold tracking-wider uppercase">
                {item.refused ? (
                  <span className="inline-flex items-center gap-1 text-amber-300">
                    <ShieldOff className="h-2.5 w-2.5" />
                    Refused · Out of scope
                  </span>
                ) : (
                  <span className="inline-flex items-center gap-1 text-emerald-300">
                    <ShieldCheck className="h-2.5 w-2.5" />
                    {item.source === 'gemini-verified' ? 'Gemini Verified' : 'DB Verified'}
                    {item.numbersVerified > 0 ? ` · ${item.numbersVerified} nums` : ''}
                  </span>
                )}
              </div>
            </div>
          </div>
        ))}

        {asking && (
          <div className="flex items-center gap-2 rounded-xl border border-sky-400/25 bg-sky-950/20 px-3 py-2 text-[11px] text-sky-200">
            <Sparkles className="h-3.5 w-3.5 animate-pulse" />
            Checking stored match data…
          </div>
        )}

        {error && (
          <p className="rounded-lg border border-rose-500/35 bg-rose-500/10 px-2.5 py-1.5 text-[11px] text-rose-200">
            {error}
          </p>
        )}
        <div ref={endRef} />
      </div>

      {/* Persistent quick chips */}
      <div className="scroll-thin mt-2 flex gap-1.5 overflow-x-auto pb-1">
        {SUGGESTIONS.map((s) => (
          <button
            key={s}
            type="button"
            disabled={asking}
            onClick={() => submitQuestion(s)}
            className="shrink-0 rounded-full border border-white/12 bg-white/[0.04] px-2.5 py-0.5 text-[10px] font-medium text-slate-300 transition hover:border-sky-400/40 hover:text-white disabled:opacity-45"
          >
            {s}
          </button>
        ))}
        {history.length > 0 && (
          <button
            type="button"
            onClick={() => setHistory([])}
            className="shrink-0 rounded-full border border-white/10 bg-white/[0.03] px-2 py-0.5 text-[10px] text-slate-400 hover:text-white"
          >
            Clear
          </button>
        )}
      </div>

      {/* Composer + Voice Mic */}
      <form
        onSubmit={(e) => {
          e.preventDefault();
          submitQuestion(question);
        }}
        className="mt-1.5 flex items-center gap-1.5"
      >
        <button
          type="button"
          onClick={handleVoiceToggle}
          title={listening ? 'Stop listening' : 'Ask using your voice'}
          aria-label={listening ? 'Stop voice input' : 'Start voice input'}
          className={`relative inline-flex h-8 w-8 shrink-0 items-center justify-center rounded-xl border transition ${
            listening
              ? 'border-rose-400 bg-rose-500 text-white'
              : 'border-white/12 bg-white/[0.05] text-sky-300 hover:bg-white/10'
          }`}
        >
          {listening && <span className="absolute inset-0 rounded-xl bg-rose-400 animate-mic-wave" />}
          {listening ? <MicOff className="relative h-3.5 w-3.5" /> : <Mic className="relative h-3.5 w-3.5" />}
        </button>

        <input
          ref={inputRef}
          type="text"
          value={question}
          onChange={(e) => setQuestion(e.target.value)}
          placeholder={listening ? 'Listening…' : 'Ask about this match'}
          maxLength={300}
          aria-label="Ask the match a question"
          className="min-w-0 flex-1 rounded-xl border border-white/10 bg-[#080B10] px-2.5 py-2 text-xs text-white placeholder:text-slate-500"
        />

        <button
          type="submit"
          disabled={asking || !question.trim()}
          className="shrink-0 rounded-xl bg-sky-400 px-3 py-2 text-xs font-bold text-slate-950 transition hover:bg-sky-300 disabled:opacity-45"
        >
          Ask
        </button>
      </form>
    </section>
  );
}
