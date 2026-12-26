# Krikbuzz Live

> **Live Demo:** **[https://krikbuzz-live-pqsz.onrender.com](https://krikbuzz-live-pqsz.onrender.com)** · **GitHub:** [harshitkmr03/krikbuzz-live](https://github.com/harshitkmr03/krikbuzz-live)

A real-time, mobile-first cricket match centre with raw WebSocket fan-out, gap-free reconnect replay, over predictions, AI-moderated fan chat, and grounded Gemini AI commentary & Q&A.

Built as a **Java 21 + Spring Boot 3 modular monolith** serving a **React 18 + Vite + Tailwind CSS** PWA from a **single Docker image** (one HTTPS/WSS URL for API, WebSockets, UI, and the always-live `demo` match simulator).

---

## Highlights & Feature Coverage

| Area | Implemented |
| :--- | :--- |
| **M1 · Auth & RBAC** | Stateless JWT (`JwtAuthenticationFilter`), BCrypt password hashing, server-enforced `fan` / `admin` roles (`signup` always assigns `fan`; `POST /api/matches/:id/simulate` strictly `admin` → `401`/`403`/`200`). |
| **M2 · Live Feed & Scorecard** | Sequenced deliveries (`UNIQUE (match_id, seq)`), exact legal-ball overs (`0.5 → 1.0`), wides/no-balls/byes/leg-byes, CRR/RRR, batting & bowling tables, fall of wickets. |
| **M3 · Realtime & Replay** | Raw JSON WebSocket hub at `/ws?matchId=<id>&since=<seq>` (no STOMP overhead), replay-before-live buffering with `seq` deduplication, per-session slow-client protection, live RTT latency pill, and a **"Test Reconnect Replay"** button in the UI so you can watch a 6s drop recover zero missed balls. |
| **M4 · Predictions & Leaderboard** | Pre-over bucket picks (`0-5`, `6-10`, `11+`), locked once the first ball of the over is bowled, duplicate picks blocked (`409` + DB unique constraint), automatic scoring (**10 exact / 3 adjacent / 0 miss**), live WS leaderboard updates. |
| **M5 · Fan Chat & Moderation** | Realtime broadcast, thread-safe sliding-window rate limiter (**5 messages / 10s → HTTP 429** with `Retry-After`), two-layer moderation (leetspeak-normalized English/Hinglish filter + optional Gemini moderation → **HTTP 422**). |
| **M6 · Grounded AI** | **(a)** Non-blocking async single-line commentary per ball (`@Async("aiExecutor")`, never delays WS fan-out); **(b)** *Ask the Match* grounded exclusively in computed DB `MatchFacts` with a code-level `NumericFactVerifier` and explicit refusal for out-of-scope questions. Graceful deterministic fallback when Gemini is unavailable. |
| **M7 · Product & Engineering** | Mobile-first dark broadcast UI, bottom tabs on mobile + 3-column command centre on desktop, loading/empty/error states, `aria-live` score & wicket announcements, keyboard shortcuts (`/` focuses Ask AI), JUnit 5 + MockMvc tests, 50-client WS load test, GitHub Actions CI. |
| **G1 · Multi-Instance Scaling** | Optional **Redis Pub/Sub** bridge (`REDIS_ENABLED=true`) + `docker-compose.yml` running **PostgreSQL + Redis + 2 Spring Boot instances + Nginx**. |
| **G2 · AI Innings Summary** | Automatically generates an innings recap with **3 grounded highlights** when an innings completes and broadcasts it live. |
| **Bonus (+30)** | **PWA offline scorecard** (`manifest.webmanifest`, `sw.js`, cached last-known state + auto-resync), **Web Push wicket alerts** (VAPID + browser Notification fallback), **Voice "Ask the Match"** (Web Speech API + optional TTS read-back). |

---

## Required API & WebSocket Contract

| Method & Path | Auth | Description |
| :--- | :--- | :--- |
| `GET /api/health` | Public | Returns `{ "status": "ok", "instance": "...", ... }` |
| `POST /api/auth/signup` | Public | `{ email, password, name }` → `{ token, user }` (`role: "fan"`) |
| `POST /api/auth/login` | Public | `{ email, password }` → `{ token, user }` |
| `GET /api/matches` | Public | Lists matches including always-live `demo` |
| `GET /api/matches/:id/balls?since=<seq>` | Public | Returns `{ balls: [...] }` strictly after `seq`, ascending |
| `GET /api/matches/:id/scorecard` | Public | Full batting, bowling, extras, fall of wickets |
| `WS /ws?matchId=<id>&since=<seq>` | Public | Raw JSON frames (`type: "ball"`, increasing integer `seq`) |
| `POST /api/matches/:id/predictions` | Bearer | `{ innings, over, bucket }` (`0-5`, `6-10`, `11+`) |
| `GET /api/matches/:id/leaderboard` | Public | Live prediction leaderboard |
| `GET /api/matches/:id/chat` | Public | Recent fan chat messages |
| `POST /api/matches/:id/chat` | Bearer | `{ text }` — `429` over 5/10s, `422` if abusive |
| `POST /api/matches/:id/ask` | Public | `{ question }` → `{ answer, grounded, refused, numbersVerified, citations }` |
| `GET /api/matches/:id/summary` | Public | G2 innings summaries with 3 highlights |
| `POST /api/matches/:id/simulate` | **Admin** | Trigger custom or random delivery (`401`/`403` otherwise) |

---

## Quick Start (Local Development)

### 0. Environment Variables (`.env.example`)
Copy [`.env.example`](./.env.example) as a reference for all configurable values (no secrets are committed to this repository).
- Local development runs out-of-the-box with zero external setup (embedded H2 PostgreSQL-mode DB + deterministic grounded AI fallback).
- Production uses PostgreSQL (e.g. Neon), `GEMINI_API_KEY`, a strong `JWT_SECRET` (32+ chars), and optional Redis (`REDIS_ENABLED=true`, `REDIS_URL`).

### Test Logins (Seeded / Evaluation)
| Role | Email | Password | Notes |
| :--- | :--- | :--- | :--- |
| **Admin** | `admin@krikbuzz.live` | `Admin@12345` | Override via `ADMIN_EMAIL` / `ADMIN_PASSWORD` env vars in production; allowed to call `POST /api/matches/:id/simulate` |
| **Fan** | *Any new email* | *≥ 6 chars* | Sign up via UI or `POST /api/auth/signup` — server always assigns `role: "fan"` |

### 1. Run Backend (zero-config H2 PostgreSQL-mode DB)
```bash
cd backend
mvn spring-boot:run
```
Runs at `http://localhost:8080` with the always-live `demo` match automatically seeded and advancing every 2.8 seconds.

### 2. Run Frontend
```bash
cd frontend
npm install
npm run dev
```
Opens at `http://localhost:5173` (proxies `/api` and `/ws` to `http://localhost:8080`).

### 3. Run 2-Instance Scaled Cluster with PostgreSQL + Redis + Nginx (G1)
```bash
docker compose up --build
```
Serves `http://localhost:8080` load-balanced across `app-1` and `app-2`, connected via Redis Pub/Sub!

---

## Testing

### Unit & Contract Integration Tests (JUnit 5 + MockMvc)
```bash
cd backend
mvn test
```
Covers health, signup/login/RBAC, legal-ball scorecard math, replay-before-live buffer deduplication, prediction lock/duplicate/scoring (10/3/0), sliding-window rate limiter (`429`), chat moderation (`422`), `NumericFactVerifier`, and grounded *Ask the Match* + refusal.

### 50-Client Realtime WebSocket & Replay Load Test
```bash
node scripts/ws-load-test.mjs http://localhost:8080 admin@krikbuzz.live Admin@12345
```
Connects 50 concurrent raw WebSocket clients, triggers live deliveries, measures p50/p95/p99/max latency (<1s target), disconnects 10 clients mid-match, triggers 3 more balls, reconnects with `?since=<lastSeq>`, and verifies **zero missed balls and strict ascending order**.

---

## Production Deployment (Single URL)

Deploy the root `Dockerfile` on any Docker host (Render, Railway, Fly.io, DigitalOcean, Azure, Oracle Cloud) with:
- `SPRING_DATASOURCE_URL` → Neon / PostgreSQL JDBC URL (recommended so data persists beyond 30-day free-tier expiries)
- `JWT_SECRET` → strong random secret (32+ chars)
- `ADMIN_EMAIL`, `ADMIN_PASSWORD` → seeded admin credentials
- `GEMINI_API_KEY` → optional (falls back gracefully to deterministic DB-grounded engine)
- `REDIS_ENABLED=true` & `REDIS_URL` → optional (enables cross-instance WS fan-out)

See [ARCHITECTURE.md](./ARCHITECTURE.md) for system design, data model, replay algorithm, anti-hallucination guardrails, and the 100,000-fan scaling analysis.

---

## Recent Engineering Upgrades & Verified Benchmarks
- **Cycle-Preserving Leaderboard:** `predictions` scopes its unique constraint by `cycle_number`, preserving earned points across demo match resets while allowing fresh Cycle #2 predictions.
- **Stale-Cursor WS Safeguard:** If a match loops while a fan is disconnected (`since > latestSeq`), the server emits `cursorReset: true` and replays cleanly from `seq = 0`.
- **Distributed Rate Limiter (G1):** When `REDIS_ENABLED=true`, `SlidingWindowRateLimiter` upgrades automatically to an atomic **Redis Lua Sorted-Set script** so the `5 msg / 10s` limit stays exact across `app-1` and `app-2`.
- **Manhattan Chart:** Pure HTML/CSS Runs-Per-Over bar chart with wicket dots inside the full Scorecard modal.
- **Verified Benchmarks:**
  - **Backend Suite (`mvn test`):** `11 / 11` JUnit 5 + MockMvc tests passing.
  - **Local 50-Client WS Load Test (`scripts/ws-load-test.mjs`):** `50/50` received every live ball (`p50 = 34 ms`, `p95 = 115 ms`, Ball #19 `max = 19 ms`), and `10/10` reconnecting clients replayed missed balls strictly in order.
  - **Live Production Test (Render + Neon PostgreSQL, `wss://krikbuzz-live-pqsz.onrender.com`):** `50/50` concurrent WebSocket clients connected and received every live delivery (**`SEQ #14` fan-out spread `103 ms`**, **`SEQ #15` fan-out spread `3 ms`**), `10/10` reconnecting clients replayed strictly in order, real **`gemini-flash-lite-latest`** commentary & `gemini-verified` Ask the Match live, chat moderation `422` & rate-limit `429` verified, and `0` console errors.

---

## AI Usage Log
| Stage | How AI Tools Were Used | What I Verified / Owned |
| :--- | :--- | :--- |
| **Architecture & Stack** | Brainstormed modular monolith vs. microservices, raw `TextWebSocketHandler` vs. STOMP, and PostgreSQL/Redis scaling trade-offs tailored to my Java/Spring Boot/React background. | Chose final stack, data model constraints, and deployment architecture. |
| **Backend Implementation** | Assisted with scaffolding Spring Boot modules (`auth`, `match`, `ball`, `ws`, `prediction`, `chat`, `ai`, `push`, `simulator`), Redis Lua sliding-window script, and JUnit 5 tests. | Caught & fixed Spring `@Transactional` self-invocation proxy bypass (`afterCommit()` sync + `@Transactional` repository), `@Autowired` multi-constructor ambiguity, and stale-cursor reset edge case. |
| **Frontend & Visuals** | Assisted with React + Tailwind CSS broadcast UI, SVG stadium hero backdrop, Manhattan bar chart, Service Worker (`sw.js`), and Web Speech voice integration. | Verified live in browser; caught & fixed stale PWA v1 cache (`sw.js` upgraded to network-first for HTML), scoreboard refresh on `replay_complete`, persistent Ask AI chips, and mobile layout wrapping. |
| **Verification & Docs** | Drafted initial `README.md`, `ARCHITECTURE.md`, `Dockerfile`, `docker-compose.yml`, and GitHub Actions CI. | Ran `mvn test` (11/11), Vite build, 50-client WS load test, and live UI checks. |
