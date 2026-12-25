package com.krikbuzz.live.match;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PlayerRepository extends JpaRepository<Player, UUID> {
    List<Player> findByTeamIdOrderByBattingOrderAsc(UUID teamId);
}
