package com.krikbuzz.live.match;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PlayerInningsStatsRepository extends JpaRepository<PlayerInningsStats, UUID> {
    Optional<PlayerInningsStats> findByInningsIdAndPlayerId(UUID inningsId, UUID playerId);
    List<PlayerInningsStats> findByInningsId(UUID inningsId);
}
