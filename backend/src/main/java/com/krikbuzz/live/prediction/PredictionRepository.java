package com.krikbuzz.live.prediction;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PredictionRepository extends JpaRepository<Prediction, UUID> {
    boolean existsByUserIdAndOverId(UUID userId, UUID overId);
    List<Prediction> findByOverIdAndStatus(UUID overId, PredictionStatus status);
    List<Prediction> findByOverIdInAndStatus(List<UUID> overIds, PredictionStatus status);
}
