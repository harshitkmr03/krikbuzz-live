# Krikbuzz Live — Architecture & Design

This document explains how Krikbuzz Live is structured, why key engineering trade-offs were chosen, how edge cases like WebSocket reconnect replay and AI hallucination are prevented in code, and what breaks first at 100,000 concurrent fans.

---

## 1. High-Level System Architecture

```mermaid
flowchart LR
    Client["React + Vite PWA\n(Offline Cache + Voice + Push)"]
    LB["Nginx / Cloud Edge\n(HTTPS + WSS)"]
    App1["Spring Boot Instance 1\n(REST + Raw /ws + Simulator)"]
    App2["Spring Boot Instance 2\n(REST + Raw /ws)"]
    PG[("PostgreSQL\n(Matches, Balls, Predictions, Chat)")]
    Redis[("Redis Pub/Sub\n(Cross-instance WS events)")]
    Gemini["Gemini 2.0 Flash API\n(Async Commentary, Q&A, Moderation)"]
    Push["Web Push (VAPID)\nWicket Alerts"]

    Client <-->|HTTPS + WSS| LB
    LB <--> App1
    LB <--> App2
    App1 <--> PG
    App2 <--> PG
    App1 <-->|Publish/Subscribe| Redis
    App2 <-->|Publish/Subscribe| Redis
    App1 -.->|Async Thread Pool| Gemini
    App1 -.->|Async Thread Pool| Push
```

### Why a Modular Monolith (instead of Microservices)?
For a 5-day solo build targeting `<1s` latency on a single public URL and lean container memory (~250 MB RAM), full microservices add unnecessary network hops, distributed ordering bugs around `seq`, and 4× JVM memory overhead.

Inside `com.krikbuzz`, modules are strictly decoupled by package boundaries:
- `auth` — stateless JWT (`JwtAuthenticationFilter`), BCrypt, server-enforced `FAN`/`ADMIN` RBAC.
- `match` — match metadata and pure `ScorecardCalculator` (legal balls only, overs, CRR/RRR, extras, fall of wickets).
- `ball` — strictly sequenced delivery storage (`UNIQUE (match_id, seq)`) and replay endpoint (`?since=<seq>`).
- `simulator` — `BallSimulatorService` + `@Scheduled` always-live `demo` loop + admin-only `/simulate`.
- `ws` — raw `TextWebSocketHandler` (NO STOMP framing!), `ReplaySessionState`, `WsMessageBus`, optional `RedisPubSubBridge`.
- `prediction` — pre-over lock checks, DB unique constraint, 10/3/0 scoring, live leaderboard broadcast.
- `chat` — thread-safe `SlidingWindowRateLimiter` (5 msg / 10s → `429`), two-layer `ModerationService` (`422`).
- `ai` — `GeminiClient`, `MatchFactsBuilder`, `NumericFactVerifier`, async `CommentaryService`, `AskMatchService`, `InningsSummaryService`.
- `push` — VAPID Web Push subscription storage and async wicket dispatch.

When traffic reaches 100k+ fans, the first two modules designed to extract independently are the **WebSocket Fan-Out Gateway** (connection-bound) and the **AI Worker** (latency/rate-limit-bound).

---

## 2. How a Reconnecting Fan Gets Every Missed Ball (M3)

The classic bug in naive WebSocket replay is a **race window**:
1. Client sends `since=10`.
2. Server queries DB for `seq > 10` → gets `[11, 12]`.
3. Meanwhile, live ball `13` arrives *before* the client is added to the live room.
4. Client misses ball `13` forever (or receives `13` *before* `11` and `12`).

**How `MatchWebSocketHandler` + `ReplaySessionState` eliminates this race window:**

```mermaid
sequenceDiagram
    participant C as Reconnecting Client (since=10)
    participant WS as MatchWebSocketHandler
    participant DB as PostgreSQL
    participant Sim as Live Ball Fan-Out

    C->>WS: Connect /ws?matchId=demo&since=10
    WS->>WS: Register ReplaySessionState(lastSentSeq=10, replaying=true) BEFORE DB query
    WS->>DB: SELECT * FROM match_balls WHERE match_id='demo' AND seq > 10 ORDER BY seq ASC
    Sim-->>WS: Live ball #13 arrives during DB query
    WS->>WS: Buffer #13 in pendingLiveBalls queue (do not send yet)
    DB-->>WS: Returns [#11, #12, #13]
    WS->>C: Send #11 (lastSentSeq=11)
    WS->>C: Send #12 (lastSentSeq=12)
    WS->>C: Send #13 (lastSentSeq=13)
    WS->>WS: Atomically drain pendingLiveBalls: #13 skipped (13 <= 13), set replaying=false
    Sim-->>WS: Live ball #14 arrives
    WS->>C: Send #14 immediately!
```

Additionally:
- Every session is wrapped in Spring's `ConcurrentWebSocketSessionDecorator` (5s send timeout, 256 KB buffer) so a single slow 3G mobile client **never stalls** the remaining 49 fans.
- **Stale-cursor reset safeguard:** if a demo match loops back to `seq = 1` while a client is disconnected (`since > latestSeq`), the server detects `cursorReset = true` and replays cleanly from `0` while the client resets `lastSeqRef` and refreshes state.
- **Cycle-preserving leaderboard:** `predictions` scopes its unique constraint by `cycle_number`, so match loops clear only dangling unscored picks while preserving every fan's earned leaderboard points.
- The frontend (`useMatchSocket.js`) also tracks `lastSeqRef` and deduplicates defensively on the client side.

---

## 3. How We Stop the AI From Inventing Stats (M6)

We do **not** use vector RAG over free-text chunks for cricket stats (RAG frequently blends numbers across overs and causes hallucinations). Instead, we apply a **3-layer deterministic grounding pipeline** inspired by code-level safety overrides:

1. **Out-of-scope Guardrail (pre-LLM):** Regex checks immediately refuse questions about weather, future schedules, betting odds, player personal info, or historical external matches — zero LLM cost, zero hallucination risk.
2. **Exact DB Facts Injection:** `MatchFactsBuilder` runs `ScorecardCalculator` over persisted `match_balls` rows and builds a compact, verified `MatchFacts` snapshot **plus** an `allowedNumbers` set containing every valid run, wicket, over, SR, economy, boundary, and total.
3. **Post-Generation Numeric Verifier (`NumericFactVerifier`):** Every numeric token in Gemini's response is extracted via regex and verified against `allowedNumbers`.
   - If Gemini invents **even one** unverified number, its output is **rejected** and replaced with the 100% deterministic DB-computed answer.
   - Commentary runs asynchronously on `aiExecutor` (`@Async`) **after** the ball is persisted and broadcast over WS, so slow/failed LLM responses add **0 ms** to live fan-out.
   - If `GEMINI_API_KEY` is unset or rate-limited, all AI features fall back seamlessly to the strictly DB-grounded deterministic engine.

---

## 4. Database Schema & Key Constraints

| Table | Purpose | Key Constraints / Indexes |
| :--- | :--- | :--- |
| `users` | Accounts (`fan`, `admin`) | `UNIQUE (email)` |
| `matches` | Match state & metadata | PK `id` (`"demo"` seeded) |
| `match_balls` | Immutable ball-by-ball ledger | `UNIQUE (match_id, seq)`, index `(match_id, innings, over_number)` |
| `predictions` | Fan over-bucket predictions | `UNIQUE (match_id, innings, over_number, user_id)` prevents double picks at DB level |
| `chat_messages` | Moderated fan chat history | index `(match_id, created_at)` |
| `innings_summaries` | G2 AI recaps (3 highlights) | `UNIQUE (match_id, innings)` |
| `push_subscriptions` | Web Push VAPID endpoints | `UNIQUE (endpoint)` |

---

## 5. What Breaks First at 100,000 Concurrent Fans (and How We Fix It)

| Bottleneck Order | What Breaks First | Why | Production Fix |
| :--- | :--- | :--- | :--- |
| **1st** | **Single-node WebSocket fan-out & file descriptors** | One Spring Boot JVM / OS socket limit (~10k–65k FDs) and synchronous loop sending 100k frames stalls tail latency. | Run a fleet of stateless WS Gateway nodes behind L4/L7 LB with **Redis Pub/Sub** (already implemented in `RedisPubSubBridge`) + OS `ulimit` tuning + async NIO fan-out. |
| **2nd** | **Hot DB reads on reconnect storms ("thundering herd")** | If a wicket drops or a cellular tower blips, 20k fans reconnect simultaneously with `?since=N` and hammer PostgreSQL. | Cache the latest `N` serialized balls and scoreboard snapshot in **Redis** (sorted set keyed by `seq`), serve replays from Redis first, fall back to read-replicas only for older history, and add **client reconnect jitter** (exponential backoff + random jitter). |
| **3rd** | **In-memory Rate Limiter & Chat writes** | A local JVM counter allows `5 × N` messages across `N` instances, and 10k chat writes/sec saturate Postgres. | **Implemented (`RedisPubSubBridge`)**: when `REDIS_ENABLED=true`, `SlidingWindowRateLimiter` upgrades automatically to an atomic **Redis Lua Sorted-Set script** (`ZREMRANGEBYSCORE` + `ZCARD` + `ZADD` + `PEXPIRE`). Next step at 100k+ fans: batch chat inserts via a queue and enable slow-mode during wickets. |
| **4th** | **External AI API limits & Web Push bursts** | Calling Gemini per chat message or per ball under massive concurrency triggers 429s; pushing 100k wicket alerts synchronously blocks workers. | Use a single shared commentary job per ball (never per user), queue moderation/push via Kafka/SQS workers, and keep rule-based fallback warm. |
