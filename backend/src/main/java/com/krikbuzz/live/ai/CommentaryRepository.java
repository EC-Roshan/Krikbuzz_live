package com.krikbuzz.live.ai;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CommentaryRepository extends JpaRepository<Commentary, UUID> {
    List<Commentary> findByMatchIdAndBallSeqGreaterThanOrderByBallSeqAsc(String matchId, long sinceSeq);
}
