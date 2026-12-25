import { create } from 'zustand';
import type {
  BallDto,
  ChatMessageDto,
  CommentaryDto,
  InningsSummaryWsEvent,
  LeaderboardEntryDto,
  MatchSummaryDto,
  ScorecardResponse,
} from '@/types/api';

export type ConnectionStatus = 'connecting' | 'live' | 'reconnecting' | 'offline' | 'error';

const MAX_RECENT_BALLS = 180;
const MAX_CHAT_MESSAGES = 150;

export interface CommentaryItem {
  text: string;
  source: 'AI' | 'CACHE' | 'FALLBACK';
}

interface MatchState {
  connectionStatus: ConnectionStatus;
  matchSummary: MatchSummaryDto | null;
  scorecard: ScorecardResponse | null;
  recentBalls: BallDto[];
  commentaryBySeq: Record<number, CommentaryItem>;
  leaderboardEntries: LeaderboardEntryDto[];
  chatMessages: ChatMessageDto[];
  inningsHighlights: InningsSummaryWsEvent | null;
  lastAppliedSeq: number;
  lastUpdatedAt: string | null;
  isStaleOffline: boolean;

  setConnectionStatus: (status: ConnectionStatus) => void;
  applyInitialSnapshot: (params: {
    summary: MatchSummaryDto;
    scorecard: ScorecardResponse | null;
    balls: BallDto[];
    commentary: CommentaryDto[];
    isOffline?: boolean;
  }) => void;
  applyBall: (ball: BallDto) => 'applied' | 'duplicate' | 'gap';
  applyCommentary: (ballSeq: number, item: CommentaryItem) => void;
  setLeaderboard: (entries: LeaderboardEntryDto[]) => void;
  setChatHistory: (messages: ChatMessageDto[]) => void;
  appendChatMessage: (message: ChatMessageDto) => void;
  setInningsHighlights: (summary: InningsSummaryWsEvent) => void;
  setScorecard: (scorecard: ScorecardResponse) => void;
  setMatchSummary: (summary: MatchSummaryDto) => void;
}

export const useMatchStore = create<MatchState>((set, get) => ({
  connectionStatus: 'connecting',
  matchSummary: null,
  scorecard: null,
  recentBalls: [],
  commentaryBySeq: {},
  leaderboardEntries: [],
  chatMessages: [],
  inningsHighlights: null,
  lastAppliedSeq: 0,
  lastUpdatedAt: null,
  isStaleOffline: false,

  setConnectionStatus: (connectionStatus) => set({ connectionStatus }),

  applyInitialSnapshot: ({ summary, scorecard, balls, commentary, isOffline = false }) => {
    const current = get();
    // Never let an older REST snapshot overwrite a newer WebSocket score
    if (current.lastAppliedSeq > summary.lastSeq && current.matchSummary) {
      return;
    }

    const commentaryMap: Record<number, CommentaryItem> = { ...current.commentaryBySeq };
    for (const c of commentary) {
      commentaryMap[c.ballSeq] = { text: c.text, source: c.source };
    }

    const mergedBalls = mergeBallsBounded(current.recentBalls, balls);
    const maxSeq = Math.max(summary.lastSeq, mergedBalls.at(-1)?.seq ?? 0, current.lastAppliedSeq);

    set({
      matchSummary: summary,
      scorecard: scorecard ?? current.scorecard,
      recentBalls: mergedBalls,
      commentaryBySeq: commentaryMap,
      lastAppliedSeq: maxSeq,
      lastUpdatedAt: new Date().toISOString(),
      isStaleOffline: isOffline,
    });
  },

  applyBall: (ball) => {
    const state = get();
    if (ball.seq <= state.lastAppliedSeq) {
      return 'duplicate';
    }
    if (state.lastAppliedSeq > 0 && ball.seq !== state.lastAppliedSeq + 1) {
      return 'gap';
    }

    const cycleChanged = state.matchSummary && state.matchSummary.cycleId !== ball.cycleId;
    const updatedSummary: MatchSummaryDto | null = state.matchSummary
      ? {
          ...state.matchSummary,
          cycleId: ball.cycleId,
          innings: ball.innings,
          score: ball.score,
          lastSeq: ball.seq,
        }
      : null;

    const nextBalls = mergeBallsBounded(cycleChanged ? [] : state.recentBalls, [ball]);

    set({
      matchSummary: updatedSummary,
      recentBalls: nextBalls,
      lastAppliedSeq: ball.seq,
      lastUpdatedAt: ball.committedAt,
      isStaleOffline: false,
      inningsHighlights: cycleChanged ? null : state.inningsHighlights,
    });
    return 'applied';
  },

  applyCommentary: (ballSeq, item) =>
    set((state) => ({
      commentaryBySeq: { ...state.commentaryBySeq, [ballSeq]: item },
    })),

  setLeaderboard: (entries) => set({ leaderboardEntries: entries }),

  setChatHistory: (messages) =>
    set({
      // Backend returns newest-first; display chronological oldest->newest
      chatMessages: [...messages].reverse().slice(-MAX_CHAT_MESSAGES),
    }),

  appendChatMessage: (message) =>
    set((state) => {
      if (state.chatMessages.some((m) => m.id === message.id)) {
        return state;
      }
      const next = [...state.chatMessages, message];
      return { chatMessages: next.slice(-MAX_CHAT_MESSAGES) };
    }),

  setInningsHighlights: (inningsHighlights) => set({ inningsHighlights }),

  setScorecard: (scorecard) =>
    set((state) => {
      if (state.scorecard && scorecard.lastSeq < state.scorecard.lastSeq) {
        return state;
      }
      return { scorecard };
    }),

  setMatchSummary: (summary) =>
    set((state) => {
      if (state.lastAppliedSeq > summary.lastSeq && state.matchSummary) {
        return state;
      }
      return { matchSummary: summary, isStaleOffline: false };
    }),
}));

function mergeBallsBounded(existing: BallDto[], incoming: BallDto[]): BallDto[] {
  const bySeq = new Map<number, BallDto>();
  for (const b of existing) bySeq.set(b.seq, b);
  for (const b of incoming) bySeq.set(b.seq, b);
  return Array.from(bySeq.values())
    .sort((a, b) => a.seq - b.seq)
    .slice(-MAX_RECENT_BALLS);
}
