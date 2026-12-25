package com.krikbuzz.live.prediction;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PredictionPointsRepository extends JpaRepository<PredictionPoints, UUID> {

    boolean existsByPredictionId(UUID predictionId);

    @Query("""
            SELECT pp.userId, u.name, SUM(pp.points)
            FROM PredictionPoints pp
            JOIN com.krikbuzz.live.user.User u ON u.id = pp.userId
            WHERE pp.cycleId = :cycleId
            GROUP BY pp.userId, u.name
            ORDER BY SUM(pp.points) DESC, pp.userId ASC
            """)
    List<Object[]> findLeaderboardRows(@Param("cycleId") UUID cycleId);
}
