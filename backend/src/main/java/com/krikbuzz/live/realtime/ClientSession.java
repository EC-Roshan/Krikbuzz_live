package com.krikbuzz.live.realtime;

import com.krikbuzz.live.match.MatchDtos.BallDto;
import java.io.IOException;
import java.util.TreeMap;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.atomic.AtomicBoolean;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.PingMessage;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

public class ClientSession {

    public enum SessionState {
        REPLAY,
        LIVE,
        CLOSED
    }

    public interface SessionTransport {
        String id();
        boolean isOpen();
        void sendText(String payload) throws IOException;
        void sendPing() throws IOException;
        void close(CloseStatus status) throws IOException;
    }

    public static final class WebSocketSessionTransport implements SessionTransport {
        private final WebSocketSession delegate;

        public WebSocketSessionTransport(WebSocketSession delegate) {
            this.delegate = delegate;
        }

        @Override
        public String id() {
            return delegate.getId();
        }

        @Override
        public boolean isOpen() {
            return delegate.isOpen();
        }

        @Override
        public void sendText(String payload) throws IOException {
            delegate.sendMessage(new TextMessage(payload));
        }

        @Override
        public void sendPing() throws IOException {
            delegate.sendMessage(new PingMessage());
        }

        @Override
        public void close(CloseStatus status) throws IOException {
            delegate.close(status);
        }
    }

    private final SessionTransport transport;
    private final String matchId;
    private final ArrayBlockingQueue<String> outboundQueue;
    private final int maxReplayBufferSize;
    private final TreeMap<Long, BallDto> replayBuffer = new TreeMap<>();
    private final Object stateLock = new Object();
    private final AtomicBoolean drainScheduled = new AtomicBoolean(false);

    private SessionState state = SessionState.REPLAY;
    private long lastSentSeq;

    public ClientSession(SessionTransport transport, String matchId, long since, int queueCapacity) {
        this.transport = transport;
        this.matchId = matchId;
        this.lastSentSeq = since;
        int cap = Math.max(1, queueCapacity);
        this.outboundQueue = new ArrayBlockingQueue<>(cap);
        this.maxReplayBufferSize = Math.max(64, cap * 4);
    }

    public String getId() {
        return transport.id();
    }

    public String getMatchId() {
        return matchId;
    }

    public SessionTransport getTransport() {
        return transport;
    }

    public Object getStateLock() {
        return stateLock;
    }

    public SessionState getState() {
        synchronized (stateLock) {
            return state;
        }
    }

    public long getLastSentSeq() {
        synchronized (stateLock) {
            return lastSentSeq;
        }
    }

    public void setLastSentSeq(long seq) {
        synchronized (stateLock) {
            this.lastSentSeq = seq;
        }
    }

    public void transitionToLive() {
        synchronized (stateLock) {
            if (this.state == SessionState.REPLAY) {
                this.state = SessionState.LIVE;
            }
        }
    }

    public void markClosed() {
        synchronized (stateLock) {
            this.state = SessionState.CLOSED;
            this.replayBuffer.clear();
            this.outboundQueue.clear();
        }
    }

    public boolean bufferDuringReplay(BallDto ball) {
        synchronized (stateLock) {
            if (state != SessionState.REPLAY) {
                return true;
            }
            if (!replayBuffer.containsKey(ball.seq()) && replayBuffer.size() >= maxReplayBufferSize) {
                return false;
            }
            replayBuffer.putIfAbsent(ball.seq(), ball);
            return true;
        }
    }

    public BallDto peekReplayBuffer() {
        synchronized (stateLock) {
            return replayBuffer.isEmpty() ? null : replayBuffer.firstEntry().getValue();
        }
    }

    public BallDto pollReplayBuffer() {
        synchronized (stateLock) {
            return replayBuffer.isEmpty() ? null : replayBuffer.pollFirstEntry().getValue();
        }
    }

    public boolean enqueueOutbound(String json) {
        return outboundQueue.offer(json);
    }

    public String pollOutbound() {
        return outboundQueue.poll();
    }

    public boolean tryScheduleDrain() {
        return drainScheduled.compareAndSet(false, true);
    }

    public void finishDrain() {
        drainScheduled.set(false);
    }

    public boolean hasPendingOutbound() {
        return !outboundQueue.isEmpty();
    }
}
