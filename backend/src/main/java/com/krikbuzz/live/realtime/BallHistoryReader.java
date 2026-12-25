package com.krikbuzz.live.realtime;

import com.krikbuzz.live.match.Ball;
import com.krikbuzz.live.match.BallRepository;
import com.krikbuzz.live.match.Innings;
import com.krikbuzz.live.match.InningsRepository;
import com.krikbuzz.live.match.MatchDtos.BallDto;
import com.krikbuzz.live.match.Over;
import com.krikbuzz.live.match.OverRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BallHistoryReader {

    private final BallRepository ballRepository;
    private final InningsRepository inningsRepository;
    private final OverRepository overRepository;

    public BallHistoryReader(
            BallRepository ballRepository,
            InningsRepository inningsRepository,
            OverRepository overRepository
    ) {
        this.ballRepository = ballRepository;
        this.inningsRepository = inningsRepository;
        this.overRepository = overRepository;
    }

    @Transactional(readOnly = true)
    public List<BallDto> readRangeInBatches(String matchId, long sinceExclusive, long maxSeqInclusive, int batchSize) {
        if (maxSeqInclusive <= sinceExclusive) {
            return List.of();
        }
        int safeBatch = Math.max(1, batchSize);
        List<BallDto> result = new ArrayList<>();
        long cursor = sinceExclusive;

        while (cursor < maxSeqInclusive) {
            List<Ball> chunk = ballRepository.findByMatchIdAndSeqGreaterThanAndSeqLessThanEqualOrderBySeqAsc(
                    matchId, cursor, maxSeqInclusive, PageRequest.of(0, safeBatch)
            );
            if (chunk.isEmpty()) {
                break;
            }
            result.addAll(toDtos(chunk));
            cursor = chunk.get(chunk.size() - 1).getSeq();
        }
        return result;
    }

    public List<BallDto> toDtos(List<Ball> balls) {
        if (balls.isEmpty()) {
            return List.of();
        }
        Set<UUID> inningsIds = balls.stream().map(Ball::getInningsId).collect(Collectors.toSet());
        Set<UUID> overIds = balls.stream().map(Ball::getOverId).collect(Collectors.toSet());

        Map<UUID, Short> inningsNoMap = inningsRepository.findAllById(inningsIds).stream()
                .collect(Collectors.toMap(Innings::getId, Innings::getInningsNo));
        Map<UUID, Short> overNoMap = overRepository.findAllById(overIds).stream()
                .collect(Collectors.toMap(Over::getId, Over::getOverNumber));

        return balls.stream()
                .map(b -> BallDto.from(
                        b,
                        inningsNoMap.getOrDefault(b.getInningsId(), (short) 1),
                        overNoMap.getOrDefault(b.getOverId(), (short) 1)
                ))
                .toList();
    }
}
