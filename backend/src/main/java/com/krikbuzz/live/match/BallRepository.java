package com.krikbuzz.live.match;

import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BallRepository extends JpaRepository<Ball, UUID> {
    List<Ball> findByMatchIdAndSeqGreaterThanOrderBySeqAsc(String matchId, long since);
    List<Ball> findByMatchIdAndSeqGreaterThanOrderBySeqAsc(String matchId, long since, Pageable pageable);
    List<Ball> findByMatchIdAndSeqGreaterThanAndSeqLessThanEqualOrderBySeqAsc(
            String matchId, long since, long maxSeq, Pageable pageable);
    int countByOverId(UUID overId);
}
