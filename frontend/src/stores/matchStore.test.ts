import { describe, expect, it, beforeEach } from 'vitest';
import { useMatchStore } from '@/stores/matchStore';
import type { BallDto, MatchSummaryDto } from '@/types/api';

function makeSummary(lastSeq: number, runs: number): MatchSummaryDto {
  return {
    id: 'demo',
    title: 'Krikbuzz Live Demo T20',
    status: 'LIVE',
    cycleId: 'cycle-1',
    cycleNumber: 1,
    innings: 1,
    homeTeam: { id: 't1', name: 'Indigo Strikers', shortName: 'IND', color: '#2563EB' },
    awayTeam: { id: 't2', name: 'Crimson Falcons', shortName: 'CRF', color: '#DC2626' },
    battingTeam: { id: 't1', name: 'Indigo Strikers', shortName: 'IND', color: '#2563EB' },
    bowlingTeam: { id: 't2', name: 'Crimson Falcons', shortName: 'CRF', color: '#DC2626' },
    score: {
      runs,
      wickets: 0,
      legalBalls: lastSeq,
      overs: `0.${lastSeq}`,
      runRate: 6.0,
      target: null,
      requiredRunRate: null,
    },
    lastSeq,
    nextPrediction: { innings: 1, over: 2, status: 'OPEN' },
  };
}

function makeBall(seq: number, runs: number): BallDto {
  return {
    type: 'ball',
    matchId: 'demo',
    seq,
    cycleId: 'cycle-1',
    innings: 1,
    over: 1,
    deliveryNo: seq,
    legal: true,
    batRuns: 1,
    extras: 0,
    extraType: 'NONE',
    wicket: false,
    dismissalType: null,
    batterId: 'b1',
    bowlerId: 'bw1',
    score: {
      runs,
      wickets: 0,
      legalBalls: seq,
      overs: `0.${seq}`,
      runRate: 6.0,
      target: null,
      requiredRunRate: null,
    },
    committedAt: '2026-12-25T10:00:00Z',
  };
}

describe('useMatchStore', () => {
  beforeEach(() => {
    useMatchStore.setState({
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
    });
  });

  it('rejects duplicates, detects gaps, and ignores older REST snapshots', () => {
    const s = useMatchStore.getState();
    s.applyInitialSnapshot({
      summary: makeSummary(2, 5),
      scorecard: null,
      balls: [makeBall(1, 1), makeBall(2, 5)],
      commentary: [],
    });

    expect(useMatchStore.getState().applyBall(makeBall(2, 5))).toBe('duplicate');
    expect(useMatchStore.getState().applyBall(makeBall(4, 10))).toBe('gap');
    expect(useMatchStore.getState().applyBall(makeBall(3, 9))).toBe('applied');
    expect(useMatchStore.getState().lastAppliedSeq).toBe(3);

    // Non-ball commentary never advances lastAppliedSeq
    useMatchStore.getState().applyCommentary(3, { text: 'Four!', source: 'AI' });
    expect(useMatchStore.getState().lastAppliedSeq).toBe(3);

    // Older REST snapshot (seq 2 < 3) must not overwrite newer WS score
    useMatchStore.getState().applyInitialSnapshot({
      summary: makeSummary(2, 5),
      scorecard: null,
      balls: [],
      commentary: [],
    });
    expect(useMatchStore.getState().matchSummary?.score.runs).toBe(9);
  });
});
