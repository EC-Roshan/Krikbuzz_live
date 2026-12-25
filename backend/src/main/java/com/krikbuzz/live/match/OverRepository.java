package com.krikbuzz.live.match;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OverRepository extends JpaRepository<Over, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT o FROM Over o WHERE o.inningsId = :inningsId AND o.overNumber = :overNumber")
    Optional<Over> findByInningsIdAndOverNumberForUpdate(
            @Param("inningsId") UUID inningsId,
            @Param("overNumber") short overNumber
    );

    Optional<Over> findFirstByInningsIdAndStatusOrderByOverNumberAsc(UUID inningsId, String status);

    Optional<Over> findTopByInningsIdOrderByOverNumberDesc(UUID inningsId);

    List<Over> findByInningsIdAndStatus(UUID inningsId, String status);
}
