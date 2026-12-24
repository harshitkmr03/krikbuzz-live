const TOKEN_KEY = 'krikbuzz_auth_token';
const USER_KEY = 'krikbuzz_auth_user';

export function getStoredToken() {
  try {
    return localStorage.getItem(TOKEN_KEY) || '';
  } catch {
    return '';
  }
}

export function getStoredUser() {
  try {
    const raw = localStorage.getItem(USER_KEY);
    return raw ? JSON.parse(raw) : null;
  } catch {
    return null;
  }
}

export function storeAuth(token, user) {
  try {
    localStorage.setItem(TOKEN_KEY, token);
    localStorage.setItem(USER_KEY, JSON.stringify(user));
  } catch {
    // Ignore storage quota errors
  }
}

export function clearAuth() {
  try {
    localStorage.removeItem(TOKEN_KEY);
    localStorage.removeItem(USER_KEY);
  } catch {
    // Ignore
  }
}

export class ApiError extends Error {
  constructor(message, status, data = {}) {
    super(message);
    this.status = status;
    this.data = data;
  }
}

async function request(path, options = {}) {
  const token = getStoredToken();
  const headers = {
    'Content-Type': 'application/json',
    ...(options.headers || {}),
  };
  if (token) {
    headers.Authorization = `Bearer ${token}`;
  }

  let response;
  try {
    response = await fetch(path, { ...options, headers });
  } catch (err) {
    throw new ApiError('Network unavailable. Showing offline cached scorecard.', 0);
  }

  const text = await response.text();
  let data = {};
  if (text) {
    try {
      data = JSON.parse(text);
    } catch {
      data = { error: text };
    }
  }

  if (!response.ok) {
    throw new ApiError(
      data.error || `Request failed (${response.status})`,
      response.status,
      data
    );
  }
  return data;
}

export const api = {
  health: () => request('/api/health'),
  signup: (email, password, name) =>
    request('/api/auth/signup', {
      method: 'POST',
      body: JSON.stringify({ email, password, name }),
    }),
  login: (email, password) =>
    request('/api/auth/login', {
      method: 'POST',
      body: JSON.stringify({ email, password }),
    }),
  me: () => request('/api/auth/me'),
  listMatches: () => request('/api/matches'),
  getMatch: (matchId) => request(`/api/matches/${matchId}`),
  getScorecard: (matchId) => request(`/api/matches/${matchId}/scorecard`),
  getBallsSince: (matchId, since = 0) =>
    request(`/api/matches/${matchId}/balls?since=${since}`),
  submitPrediction: (matchId, innings, over, bucket) =>
    request(`/api/matches/${matchId}/predictions`, {
      method: 'POST',
      body: JSON.stringify({ innings, over, bucket }),
    }),
  getMyPredictions: (matchId) =>
    request(`/api/matches/${matchId}/predictions/mine`),
  getLeaderboard: (matchId) =>
    request(`/api/matches/${matchId}/leaderboard`),
  getChat: (matchId) => request(`/api/matches/${matchId}/chat`),
  sendChat: (matchId, text) =>
    request(`/api/matches/${matchId}/chat`, {
      method: 'POST',
      body: JSON.stringify({ text }),
    }),
  askMatch: (matchId, question) =>
    request(`/api/matches/${matchId}/ask`, {
      method: 'POST',
      body: JSON.stringify({ question }),
    }),
  getSummaries: (matchId) => request(`/api/matches/${matchId}/summary`),
  simulateBall: (matchId, body = {}) =>
    request(`/api/matches/${matchId}/simulate`, {
      method: 'POST',
      body: JSON.stringify(body),
    }),
  togglePause: (matchId, paused) =>
    request(`/api/matches/${matchId}/simulator/pause`, {
      method: 'POST',
      body: JSON.stringify({ paused }),
    }),
  getPushPublicKey: () => request('/api/push/public-key'),
  subscribePush: (matchId, subscriptionJson) =>
    request('/api/push/subscribe', {
      method: 'POST',
      body: JSON.stringify({ ...subscriptionJson, matchId }),
    }),
};
