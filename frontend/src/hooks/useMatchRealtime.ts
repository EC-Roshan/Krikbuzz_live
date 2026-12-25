import { useCallback, useEffect, useRef } from 'react';
import { api, buildWsUrl } from '@/services/apiClient';
import { loadOfflineSnapshot, saveOfflineSnapshot } from '@/lib/offlineDb';
import { useMatchStore } from '@/stores/matchStore';
import type { MatchWsEvent } from '@/types/api';

const MATCH_ID = 'demo';

export function useMatchRealtime() {
  const wsRef = useRef<WebSocket | null>(null);
  const reconnectAttemptRef = useRef(0);
  const reconnectTimerRef = useRef<number | null>(null);
  const repairingRef = useRef(false);
  const unmountedRef = useRef(false);

  const store = useMatchStore;

  const refreshAuthoritativeViews = useCallback(async () => {
    try {
      const [matchesRes, scorecardRes, lbRes, chatRes] = await Promise.all([
        api.getMatches(),
        api.getScorecard(MATCH_ID),
        api.getLeaderboard(MATCH_ID),
        api.getChatHistory(MATCH_ID, undefined, 50),
      ]);
      const summary = matchesRes.matches.find((m) => m.id === MATCH_ID);
      if (summary) {
        store.getState().setMatchSummary(summary);
      }
      store.getState().setScorecard(scorecardRes);
      store.getState().setLeaderboard(lbRes.entries);
      store.getState().setChatHistory(chatRes.messages);
      if (summary) {
        await saveOfflineSnapshot({
          matchId: MATCH_ID,
          summary,
          scorecard: scorecardRes,
          lastAppliedSeq: Math.max(summary.lastSeq, store.getState().lastAppliedSeq),
          savedAt: new Date().toISOString(),
        });
      }
    } catch {
      // Keep current state if refresh fails
    }
  }, [store]);

  const repairGap = useCallback(async () => {
    if (repairingRef.current) return;
    repairingRef.current = true;
    try {
      const since = store.getState().lastAppliedSeq;
      const { balls } = await api.getBallsSince(MATCH_ID, since);
      for (const b of balls) {
        store.getState().applyBall(b);
      }
      await refreshAuthoritativeViews();
    } catch {
      // Will retry on next reconnect or gap
    } finally {
      repairingRef.current = false;
    }
  }, [refreshAuthoritativeViews, store]);

  const connectWs = useCallback(() => {
    if (unmountedRef.current) return;
    if (!navigator.onLine) {
      store.getState().setConnectionStatus('offline');
      return;
    }

    if (wsRef.current) {
      wsRef.current.close();
      wsRef.current = null;
    }

    const since = store.getState().lastAppliedSeq;
    store.getState().setConnectionStatus(reconnectAttemptRef.current > 0 ? 'reconnecting' : 'connecting');

    const socket = new WebSocket(buildWsUrl(MATCH_ID, since));
    wsRef.current = socket;

    socket.onopen = () => {
      if (unmountedRef.current) {
        socket.close();
        return;
      }
      const wasReconnect = reconnectAttemptRef.current > 0;
      reconnectAttemptRef.current = 0;
      store.getState().setConnectionStatus('live');
      if (wasReconnect) {
        void refreshAuthoritativeViews();
      }
    };

    socket.onmessage = (ev) => {
      try {
        const msg = JSON.parse(ev.data as string) as MatchWsEvent;
        if (msg.type === 'ball') {
          const prevCycle = store.getState().matchSummary?.cycleId;
          const prevOver = store.getState().recentBalls.at(-1)?.over;
          const res = store.getState().applyBall(msg);
          if (res === 'gap') {
            void repairGap();
            return;
          }
          if (res === 'applied') {
            if (prevCycle !== msg.cycleId || prevOver !== msg.over || msg.score.legalBalls % 6 === 0) {
              void refreshAuthoritativeViews();
            } else {
              const s = store.getState();
              if (s.matchSummary) {
                void saveOfflineSnapshot({
                  matchId: MATCH_ID,
                  summary: s.matchSummary,
                  scorecard: s.scorecard,
                  lastAppliedSeq: s.lastAppliedSeq,
                  savedAt: new Date().toISOString(),
                });
              }
            }
          }
        } else if (msg.type === 'commentary') {
          store.getState().applyCommentary(msg.ballSeq, { text: msg.text, source: msg.source });
        } else if (msg.type === 'leaderboard') {
          store.getState().setLeaderboard(msg.entries);
        } else if (msg.type === 'chat') {
          store.getState().appendChatMessage(msg.message);
        } else if (msg.type === 'innings_summary') {
          store.getState().setInningsHighlights(msg);
        }
      } catch {
        // Ignore malformed frame
      }
    };

    socket.onclose = () => {
      if (unmountedRef.current) return;
      wsRef.current = null;
      if (!navigator.onLine) {
        store.getState().setConnectionStatus('offline');
        return;
      }
      store.getState().setConnectionStatus('reconnecting');
      const attempt = reconnectAttemptRef.current++;
      const base = Math.min(15000, 1000 * Math.pow(2, Math.min(4, attempt)));
      const jitter = Math.floor(Math.random() * 500);
      reconnectTimerRef.current = window.setTimeout(connectWs, base + jitter);
    };

    socket.onerror = () => {
      // onclose handles reconnect
    };
  }, [refreshAuthoritativeViews, repairGap, store]);

  const bootstrap = useCallback(async () => {
    store.getState().setConnectionStatus(navigator.onLine ? 'connecting' : 'offline');
    try {
      const matchesRes = await api.getMatches();
      const summary = matchesRes.matches.find((m) => m.id === MATCH_ID);
      if (!summary) {
        store.getState().setConnectionStatus('error');
        return;
      }

      const sinceWindow = Math.max(0, summary.lastSeq - 120);
      const [scorecardRes, ballsRes, commentaryRes, lbRes, chatRes] = await Promise.all([
        api.getScorecard(MATCH_ID),
        api.getBallsSince(MATCH_ID, sinceWindow),
        api.getCommentarySince(MATCH_ID, sinceWindow),
        api.getLeaderboard(MATCH_ID),
        api.getChatHistory(MATCH_ID, undefined, 50),
      ]);

      store.getState().applyInitialSnapshot({
        summary,
        scorecard: scorecardRes,
        balls: ballsRes.balls,
        commentary: commentaryRes,
        isOffline: false,
      });
      store.getState().setLeaderboard(lbRes.entries);
      store.getState().setChatHistory(chatRes.messages);

      await saveOfflineSnapshot({
        matchId: MATCH_ID,
        summary,
        scorecard: scorecardRes,
        lastAppliedSeq: summary.lastSeq,
        savedAt: new Date().toISOString(),
      });

      connectWs();
    } catch {
      const cached = await loadOfflineSnapshot(MATCH_ID);
      if (cached) {
        store.getState().applyInitialSnapshot({
          summary: cached.summary,
          scorecard: cached.scorecard,
          balls: [],
          commentary: [],
          isOffline: true,
        });
        store.getState().setConnectionStatus(navigator.onLine ? 'error' : 'offline');
      } else {
        store.getState().setConnectionStatus(navigator.onLine ? 'error' : 'offline');
      }
    }
  }, [connectWs, store]);

  useEffect(() => {
    unmountedRef.current = false;
    void bootstrap();

    const handleOnline = () => {
      reconnectAttemptRef.current = 0;
      void bootstrap();
    };
    const handleOffline = () => {
      store.getState().setConnectionStatus('offline');
      if (wsRef.current) {
        wsRef.current.close();
      }
    };

    window.addEventListener('online', handleOnline);
    window.addEventListener('offline', handleOffline);

    return () => {
      unmountedRef.current = true;
      window.removeEventListener('online', handleOnline);
      window.removeEventListener('offline', handleOffline);
      if (reconnectTimerRef.current !== null) {
        clearTimeout(reconnectTimerRef.current);
      }
      if (wsRef.current) {
        wsRef.current.close();
      }
    };
  }, [bootstrap, store]);

  return { retry: bootstrap, refreshAuthoritativeViews };
}
