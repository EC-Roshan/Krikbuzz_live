package com.krikbuzz.live.match;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MatchCycleRepository extends JpaRepository<MatchCycle, UUID> {
    Optional<MatchCycle> findTopByMatchIdOrderByCycleNumberDesc(String matchId);
}
