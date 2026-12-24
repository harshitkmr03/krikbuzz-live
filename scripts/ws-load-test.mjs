#!/usr/bin/env node
/**
 * Krikbuzz Live — 50-Client Realtime WebSocket Fan-Out & Reconnect Replay Load Test
 *
 * Uses Node.js 22+ built-in WebSocket and fetch (zero extra dependencies!).
 *
 * Usage:
 *   node scripts/ws-load-test.mjs http://localhost:8080 admin@krikbuzz.live Admin@12345
 *   node scripts/ws-load-test.mjs https://your-app.onrender.com admin@krikbuzz.live Admin@12345
 */

const baseUrl = (process.argv[2] || 'http://localhost:8080').replace(/\/$/, '');
const adminEmail = process.argv[3] || process.env.ADMIN_EMAIL || 'admin@krikbuzz.live';
const adminPassword = process.argv[4] || process.env.ADMIN_PASSWORD || 'Admin@12345';
const CLIENT_COUNT = Number(process.env.CLIENTS || 50);
const MATCH_ID = process.env.MATCH_ID || 'demo';

const wsBase = baseUrl.replace(/^http/i, 'ws');

function percentile(arr, p) {
  if (!arr.length) return 0;
  const sorted = [...arr].sort((a, b) => a - b);
  const idx = Math.min(sorted.length - 1, Math.floor((p / 100) * sorted.length));
  return sorted[idx];
}

async function loginAdmin() {
  const res = await fetch(`${baseUrl}/api/auth/login`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ email: adminEmail, password: adminPassword }),
  });
  if (!res.ok) {
    throw new Error(`Admin login failed (${res.status}): ${await res.text()}`);
  }
  const data = await res.json();
  return data.token;
}

async function simulateBall(token, runs = 1) {
  const sentAt = Date.now();
  const res = await fetch(`${baseUrl}/api/matches/${MATCH_ID}/simulate`, {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      Authorization: `Bearer ${token}`,
    },
    body: JSON.stringify({ runs }),
  });
  if (!res.ok) {
    throw new Error(`Simulate failed (${res.status}): ${await res.text()}`);
  }
  const data = await res.json();
  return { seq: data.seq, sentAt };
}

function connectClient(idx, since = null) {
  return new Promise((resolve, reject) => {
    const query = since != null ? `matchId=${MATCH_ID}&since=${since}` : `matchId=${MATCH_ID}`;
    const ws = new WebSocket(`${wsBase}/ws?${query}`);
    const received = new Map();
    const order = [];
    const timer = setTimeout(() => reject(new Error(`Client ${idx} timed out connecting`)), 10000);

    ws.addEventListener('open', () => {
      clearTimeout(timer);
      resolve({ idx, ws, received, order });
    });
    ws.addEventListener('error', (err) => {
      clearTimeout(timer);
      reject(new Error(`Client ${idx} WS error: ${err.message || err.type}`));
    });
    ws.addEventListener('message', (event) => {
      try {
        const msg = JSON.parse(event.data);
        if (msg.type === 'ball' && typeof msg.seq === 'number') {
          if (!received.has(msg.seq)) {
            received.set(msg.seq, Date.now());
            order.push(msg.seq);
          }
        }
      } catch {
        // Ignore non-JSON frames
      }
    });
  });
}

async function waitForSeq(clients, targetSeq, timeoutMs = 4000) {
  const start = Date.now();
  while (Date.now() - start < timeoutMs) {
    if (clients.every((c) => c.received.has(targetSeq))) return true;
    await new Promise((r) => setTimeout(r, 15));
  }
  return false;
}

async function main() {
  console.log(`\nKrikbuzz Live WS Load Test`);
  console.log(`Target: ${baseUrl} | Clients: ${CLIENT_COUNT} | Match: ${MATCH_ID}\n`);

  const health = await fetch(`${baseUrl}/api/health`).then((r) => r.json());
  console.log(`Health check: ${JSON.stringify(health)}`);

  const token = await loginAdmin();
  console.log(`Admin authenticated.`);

  // 1. Connect 50 concurrent WebSocket fans
  const clients = await Promise.all(
    Array.from({ length: CLIENT_COUNT }, (_, i) => connectClient(i + 1))
  );
  console.log(`Connected ${clients.length}/${CLIENT_COUNT} concurrent WebSocket clients.`);

  // 2. Fire 3 live balls and measure delivery latency across ALL 50 clients
  const allLatencies = [];
  let lastSeq = 0;

  for (let round = 1; round <= 3; round++) {
    const { seq, sentAt } = await simulateBall(token, round === 2 ? 4 : 1);
    lastSeq = seq;
    const allGotIt = await waitForSeq(clients, seq, 3000);
    const missing = clients.filter((c) => !c.received.has(seq)).length;
    const roundLatencies = clients
      .filter((c) => c.received.has(seq))
      .map((c) => Math.max(0, c.received.get(seq) - sentAt));
    allLatencies.push(...roundLatencies);

    console.log(
      `Ball #${seq}: ${clients.length - missing}/${clients.length} received ` +
      `| max=${Math.max(...roundLatencies)}ms p95=${percentile(roundLatencies, 95)}ms`
    );

    if (!allGotIt) {
      throw new Error(`FAIL: ${missing} clients missed ball #${seq}`);
    }
    await new Promise((r) => setTimeout(r, 250));
  }

  // 3. Disconnect 10 clients, emit 3 balls, then reconnect with since=<lastSeq> and verify gap-free replay
  const dropCount = Math.min(10, clients.length);
  const droppedAtSeq = lastSeq;
  const droppedClients = clients.slice(0, dropCount);
  for (const c of droppedClients) c.ws.close();
  await new Promise((r) => setTimeout(r, 200));

  const expectedReplay = [];
  for (let i = 0; i < 3; i++) {
    const { seq } = await simulateBall(token, 2);
    expectedReplay.push(seq);
    lastSeq = seq;
    await new Promise((r) => setTimeout(r, 100));
  }

  console.log(`\nTesting reconnect replay for ${dropCount} clients from seq=${droppedAtSeq} (expecting [${expectedReplay.join(', ')}])...`);
  const reconnected = await Promise.all(
    droppedClients.map((_, i) => connectClient(`R${i + 1}`, droppedAtSeq))
  );

  const replayedAll = await waitForSeq(reconnected, lastSeq, 4000);
  for (const c of reconnected) {
    const got = expectedReplay.every((s) => c.received.has(s));
    const strictlyAsc = c.order.every((v, idx, arr) => idx === 0 || v > arr[idx - 1]);
    if (!got || !strictlyAsc) {
      throw new Error(`FAIL: Reconnect client ${c.idx} got order [${c.order.join(', ')}]`);
    }
  }

  if (!replayedAll) {
    throw new Error('FAIL: Not all reconnecting clients received every missed ball');
  }

  // Cleanup
  for (const c of [...clients.slice(dropCount), ...reconnected]) {
    try { c.ws.close(); } catch { /* noop */ }
  }

  const p50 = percentile(allLatencies, 50);
  const p95 = percentile(allLatencies, 95);
  const p99 = percentile(allLatencies, 99);
  const max = Math.max(...allLatencies);

  console.log(`\nPASS: All ${CLIENT_COUNT} clients received every ball in <1s AND ${dropCount}/${dropCount} reconnecting clients replayed missed balls strictly in order!`);
  console.log(`Latency summary (including HTTP trigger RTT): p50=${p50}ms | p95=${p95}ms | p99=${p99}ms | max=${max}ms\n`);

  if (max > 1000) {
    console.warn(`WARNING: max latency (${max}ms) exceeded 1000ms threshold.`);
    process.exitCode = 1;
  }
}

main().catch((err) => {
  console.error(err.message);
  process.exit(1);
});
