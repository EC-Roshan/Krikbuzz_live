package com.krikbuzz.live.ai;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AiJobRepository extends JpaRepository<AiJob, UUID> {

    @Query(value = """
            SELECT * FROM ai_jobs
            WHERE type = :type
              AND (
                (status = 'READY' AND next_attempt_at <= :now)
                OR (status = 'LEASED' AND lease_until <= :now)
              )
            ORDER BY created_at ASC
            LIMIT :limit
            FOR UPDATE SKIP LOCKED
            """, nativeQuery = true)
    List<AiJob> claimDueJobs(
            @Param("type") String type,
            @Param("now") Instant now,
            @Param("limit") int limit
    );
}
