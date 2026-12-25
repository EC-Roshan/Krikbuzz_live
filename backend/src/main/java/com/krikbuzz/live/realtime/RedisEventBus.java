package com.krikbuzz.live.realtime;

import com.krikbuzz.live.config.RealtimeProperties;
import com.krikbuzz.live.match.MatchDtos.BallDto;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.connection.Message;
import org.springframework.data.redis.connection.MessageListener;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

@Component
public class RedisEventBus implements EventBus, MessageListener {

    private static final Logger log = LoggerFactory.getLogger(RedisEventBus.class);

    public record PubSubEnvelope(
            String instanceId,
            String matchId,
            String eventType,
            String payloadJson
    ) {
    }

    private final String instanceId = UUID.randomUUID().toString();
    private final StringRedisTemplate redisTemplate;
    private final RealtimeProperties properties;
    private final MatchEventDispatcher dispatcher;
    private final ObjectMapper objectMapper;

    public RedisEventBus(
            StringRedisTemplate redisTemplate,
            RealtimeProperties properties,
            MatchEventDispatcher dispatcher,
            ObjectMapper objectMapper
    ) {
        this.redisTemplate = redisTemplate;
        this.properties = properties;
        this.dispatcher = dispatcher;
        this.objectMapper = objectMapper;
    }

    public String getInstanceId() {
        return instanceId;
    }

    @Override
    public void publish(String matchId, String eventType, String payloadJson) {
        if (!properties.redisEnabled()) {
            return;
        }
        String channel = properties.redisChannelPrefix() + matchId;
        String envelopeJson = objectMapper.writeValueAsString(
                new PubSubEnvelope(instanceId, matchId, eventType, payloadJson)
        );
        redisTemplate.convertAndSend(channel, envelopeJson);
    }

    @Override
    public void onMessage(Message message, byte[] pattern) {
        try {
            String raw = new String(message.getBody(), StandardCharsets.UTF_8);
            PubSubEnvelope envelope = objectMapper.readValue(raw, PubSubEnvelope.class);
            if (instanceId.equals(envelope.instanceId())) {
                return;
            }
            if ("BALL".equals(envelope.eventType())) {
                BallDto ball = objectMapper.readValue(envelope.payloadJson(), BallDto.class);
                dispatcher.dispatchBall(ball);
            } else {
                dispatcher.dispatchNonBallEvent(envelope.matchId(), envelope.payloadJson());
            }
        } catch (Exception ex) {
            log.warn("Failed to process Redis Pub/Sub message", ex);
        }
    }
}
