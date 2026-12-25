import { useAuthStore } from '@/stores/authStore';
import type {
  AskResponse,
  AuthResponse,
  BallDto,
  ChatHistoryResponse,
  ChatMessageDto,
  CommentaryDto,
  LeaderboardResponse,
  MatchSummaryDto,
  PredictionBucketCode,
  PredictionResponse,
  ScorecardResponse,
} from '@/types/api';

const API_BASE = (import.meta.env.VITE_API_BASE_URL as string | undefined)?.replace(/\/+$/, '') || '';

export class ApiClientError extends Error {
  readonly status: number;
  readonly code: string;
  readonly retryAfter?: number;

  constructor(status: number, code: string, message: string, retryAfter?: number) {
    super(message);
    this.status = status;
    this.code = code;
    this.retryAfter = retryAfter;
  }
}

export function buildWsUrl(matchId: string, since: number): string {
  const configured = (import.meta.env.VITE_WS_BASE_URL as string | undefined)?.replace(/\/+$/, '');
  if (configured) {
    return `${configured}/ws?matchId=${encodeURIComponent(matchId)}&since=${since}`;
  }
  const protocol = window.location.protocol === 'https:' ? 'wss:' : 'ws:';
  return `${protocol}//${window.location.host}/ws?matchId=${encodeURIComponent(matchId)}&since=${since}`;
}

async function request<T>(path: string, init: RequestInit = {}): Promise<T> {
  const token = useAuthStore.getState().token;
  const headers = new Headers(init.headers);
  if (init.body && !headers.has('Content-Type')) {
    headers.set('Content-Type', 'application/json');
  }
  if (token && !headers.has('Authorization')) {
    headers.set('Authorization', `Bearer ${token}`);
  }

  const res = await fetch(`${API_BASE}${path}`, { ...init, headers });
  if (!res.ok) {
    let code = 'HTTP_ERROR';
    let message = `Request failed (${res.status})`;
    try {
      const json = (await res.json()) as { error?: { code?: string; message?: string } };
      if (json?.error?.code) code = json.error.code;
      if (json?.error?.message) message = json.error.message;
    } catch {
      // ignore non-JSON error body
    }
    const retryRaw = res.headers.get('Retry-After');
    const retryAfter = retryRaw ? Number(retryRaw) : undefined;
    throw new ApiClientError(res.status, code, message, Number.isFinite(retryAfter) ? retryAfter : undefined);
  }
  return (await res.json()) as T;
}

export const api = {
  health: () => request<{ status: string }>('/api/health'),

  signup: (email: string, password: string, name: string) =>
    request<AuthResponse>('/api/auth/signup', {
      method: 'POST',
      body: JSON.stringify({ email, password, name }),
    }),

  login: (email: string, password: string) =>
    request<AuthResponse>('/api/auth/login', {
      method: 'POST',
      body: JSON.stringify({ email, password }),
    }),

  getMatches: () => request<{ matches: MatchSummaryDto[] }>('/api/matches'),

  getBallsSince: (matchId: string, since: number) =>
    request<{ balls: BallDto[] }>(`/api/matches/${encodeURIComponent(matchId)}/balls?since=${since}`),

  getScorecard: (matchId: string) =>
    request<ScorecardResponse>(`/api/matches/${encodeURIComponent(matchId)}/scorecard`),

  getCommentarySince: (matchId: string, since: number) =>
    request<CommentaryDto[]>(`/api/matches/${encodeURIComponent(matchId)}/commentary?since=${since}`),

  submitPrediction: (
    matchId: string,
    payload: { innings: number; over: number; bucket: PredictionBucketCode; cycleId?: string }
  ) =>
    request<PredictionResponse>(`/api/matches/${encodeURIComponent(matchId)}/predictions`, {
      method: 'POST',
      body: JSON.stringify(payload),
    }),

  getLeaderboard: (matchId: string) =>
    request<LeaderboardResponse>(`/api/matches/${encodeURIComponent(matchId)}/leaderboard`),

  getChatHistory: (matchId: string, before?: string, limit = 50) => {
    const q = new URLSearchParams({ limit: String(limit) });
    if (before) q.set('before', before);
    return request<ChatHistoryResponse>(`/api/matches/${encodeURIComponent(matchId)}/chat?${q.toString()}`);
  },

  postChat: (matchId: string, text: string) =>
    request<ChatMessageDto>(`/api/matches/${encodeURIComponent(matchId)}/chat`, {
      method: 'POST',
      body: JSON.stringify({ text }),
    }),

  askMatch: (matchId: string, question: string) =>
    request<AskResponse>(`/api/matches/${encodeURIComponent(matchId)}/ask`, {
      method: 'POST',
      body: JSON.stringify({ question }),
    }),

  simulateBall: (matchId: string) =>
    request<{ ball: BallDto }>(`/api/matches/${encodeURIComponent(matchId)}/simulate`, {
      method: 'POST',
      body: '{}',
    }),
};
