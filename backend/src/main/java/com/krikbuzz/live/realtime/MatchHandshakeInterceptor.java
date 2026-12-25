package com.krikbuzz.live.realtime;

import com.krikbuzz.live.config.CorsProperties;
import com.krikbuzz.live.match.Match;
import com.krikbuzz.live.match.MatchRepository;
import java.util.Arrays;
import java.util.Map;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.HandshakeInterceptor;
import org.springframework.web.util.UriComponentsBuilder;

@Component
public class MatchHandshakeInterceptor implements HandshakeInterceptor {

    public static final String ATTR_MATCH_ID = "matchId";
    public static final String ATTR_SINCE = "since";

    private final MatchRepository matchRepository;
    private final CorsProperties corsProperties;

    public MatchHandshakeInterceptor(MatchRepository matchRepository, CorsProperties corsProperties) {
        this.matchRepository = matchRepository;
        this.corsProperties = corsProperties;
    }

    @Override
    public boolean beforeHandshake(
            ServerHttpRequest request,
            ServerHttpResponse response,
            WebSocketHandler wsHandler,
            Map<String, Object> attributes
    ) {
        String origin = request.getHeaders().getFirst(HttpHeaders.ORIGIN);
        if (origin != null && !isOriginAllowed(origin)) {
            response.setStatusCode(HttpStatus.FORBIDDEN);
            return false;
        }

        var params = UriComponentsBuilder.fromUri(request.getURI()).build().getQueryParams();
        String matchId = params.getFirst("matchId");
        if (matchId == null || matchId.isBlank()) {
            response.setStatusCode(HttpStatus.BAD_REQUEST);
            return false;
        }

        long since = 0L;
        String sinceRaw = params.getFirst("since");
        if (sinceRaw != null && !sinceRaw.isBlank()) {
            try {
                since = Long.parseLong(sinceRaw.trim());
            } catch (NumberFormatException ex) {
                response.setStatusCode(HttpStatus.BAD_REQUEST);
                return false;
            }
        }
        if (since < 0) {
            response.setStatusCode(HttpStatus.BAD_REQUEST);
            return false;
        }

        Match match = matchRepository.findById(matchId.trim()).orElse(null);
        if (match == null) {
            response.setStatusCode(HttpStatus.NOT_FOUND);
            return false;
        }
        if (since > match.getLastSeq()) {
            response.setStatusCode(HttpStatus.BAD_REQUEST);
            return false;
        }

        attributes.put(ATTR_MATCH_ID, match.getId());
        attributes.put(ATTR_SINCE, since);
        return true;
    }

    @Override
    public void afterHandshake(
            ServerHttpRequest request,
            ServerHttpResponse response,
            WebSocketHandler wsHandler,
            Exception exception
    ) {
    }

    private boolean isOriginAllowed(String origin) {
        String configured = corsProperties.allowedOrigin();
        if (configured == null || configured.isBlank() || "*".equals(configured.trim())) {
            return true;
        }
        return Arrays.stream(configured.split(","))
                .map(String::trim)
                .anyMatch(allowed -> allowed.equalsIgnoreCase(origin.trim()));
    }
}
