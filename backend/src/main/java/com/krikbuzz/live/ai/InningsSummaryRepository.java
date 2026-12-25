package com.krikbuzz.live.ai;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InningsSummaryRepository extends JpaRepository<InningsSummary, UUID> {
}
