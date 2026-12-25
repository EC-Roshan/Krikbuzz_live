import ws from 'k6/ws';
import { check } from 'k6';
import { Trend, Counter } from 'k6/metrics';

const liveDeliveryLagMs = new Trend('ws_live_delivery_lag_ms');
const replayMsgs = new Counter('ws_replay_msgs');
const missingSeqCount = new Counter('ws_missing_seq_count');
const duplicateSeqCount = new Counter('ws_duplicate_seq_count');
const reconnectCount = new Counter('ws_reconnect_count');

export const options = {
  scenarios: {
    live_fans: {
      executor: 'per-vu-iterations',
      vus: 50,
      iterations: 1,
      maxDuration: '3m15s',
    },
  },
};

const BASE_WS_URL = __ENV.WS_URL || 'ws://localhost:8080/ws';
const MATCH_ID = __ENV.MATCH_ID || 'demo';

export default function () {
  let lastSeq = Number(__ENV.SINCE || 0);
  const initialSince = lastSeq;
  let firstLiveSeen = false;

  const url = `${BASE_WS_URL}?matchId=${MATCH_ID}&since=${lastSeq}`;
  const res = ws.connect(url, {}, function (socket) {
    socket.on('message', function (raw) {
      const msg = JSON.parse(raw);
      if (msg.type !== 'ball') return;

      if (msg.seq <= lastSeq) {
        duplicateSeqCount.add(1);
        return;
      }
      if (firstLiveSeen && msg.seq !== lastSeq + 1) {
        missingSeqCount.add(msg.seq - lastSeq - 1);
      }
      lastSeq = msg.seq;

      // Separate historical replay from live event delivery
      if (msg.seq <= initialSince) {
        replayMsgs.add(1);
        return;
      }
      const lag = msg.committedAt ? Date.now() - Date.parse(msg.committedAt) : 0;
      if (!firstLiveSeen && lag > 3000) {
        replayMsgs.add(1);
        return;
      }
      firstLiveSeen = true;
      liveDeliveryLagMs.add(lag);
      check(lag, { 'live ball delivered within 1000ms': (v) => v <= 1000 });
    });

    socket.on('close', function () {
      reconnectCount.add(1);
    });

    socket.setTimeout(function () {
      socket.close();
    }, 180000);
  });

  check(res, { 'ws status 101': (r) => r && r.status === 101 });
}
