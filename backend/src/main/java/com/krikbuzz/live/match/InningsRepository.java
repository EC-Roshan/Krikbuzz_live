package com.krikbuzz.live.match;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InningsRepository extends JpaRepository<Innings, UUID> {
    Optional<Innings> findByCycleIdAndStatus(UUID cycleId, String status);
    Optional<Innings> findByCycleIdAndInningsNo(UUID cycleId, short inningsNo);
    List<Innings> findByCycleIdOrderByInningsNoAsc(UUID cycleId);
}
