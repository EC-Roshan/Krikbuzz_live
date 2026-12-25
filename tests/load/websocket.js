import ws from 'k6/ws';
import { check } from 'k6';
import { Trend, Counter } from 'k6/metrics';

const deliveryLagMs = new Trend('ws_delivery_lag_ms');
const missingSeqCount = new Counter('ws_missing_seq_count');
const duplicateSeqCount = new Counter('ws_duplicate_seq_count');
const reconnectCount = new Counter('ws_reconnect_count');

export const options = {
  vus: 50,
  duration: '3m',
};

const BASE_WS_URL = __ENV.WS_URL || 'ws://localhost:8080/ws';
const MATCH_ID = __ENV.MATCH_ID || 'demo';

export default function () {
  let lastSeq = Number(__ENV.SINCE || 0);
  let firstSeq = null;

  function connect() {
    const url = `${BASE_WS_URL}?matchId=${MATCH_ID}&since=${lastSeq}`;
    const res = ws.connect(url, {}, function (socket) {
      socket.on('message', function (raw) {
        const msg = JSON.parse(raw);
        if (msg.type !== 'ball') return;

        if (msg.seq <= lastSeq) {
          duplicateSeqCount.add(1);
          return;
        }
        if (firstSeq !== null && msg.seq !== lastSeq + 1) {
          missingSeqCount.add(msg.seq - lastSeq - 1);
        }
        if (firstSeq === null) {
          firstSeq = msg.seq;
        }
        lastSeq = msg.seq;

        if (msg.committedAt) {
          const lag = Date.now() - Date.parse(msg.committedAt);
          deliveryLagMs.add(lag);
          check(lag, { 'delivered within 1000ms': (v) => v <= 1000 });
        }
      });

      socket.on('close', function () {
        reconnectCount.add(1);
      });

      socket.setTimeout(function () {
        socket.close();
      }, 175000);
    });

    check(res, { 'ws status 101': (r) => r && r.status === 101 });
  }

  connect();
}
