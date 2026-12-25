package com.krikbuzz.live.chat;

import com.krikbuzz.live.chat.ChatDtos.ChatMessageDto;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ChatMessageRepository extends JpaRepository<ChatMessage, UUID> {

    @Query("""
            SELECT new com.krikbuzz.live.chat.ChatDtos$ChatMessageDto(cm.id, u.name, cm.text, cm.createdAt)
            FROM ChatMessage cm
            JOIN com.krikbuzz.live.user.User u ON u.id = cm.userId
            WHERE cm.matchId = :matchId
              AND cm.moderationStatus = 'APPROVED'
            ORDER BY cm.createdAt DESC, cm.id DESC
            """)
    List<ChatMessageDto> findRecentApproved(@Param("matchId") String matchId, Pageable pageable);

    @Query("""
            SELECT new com.krikbuzz.live.chat.ChatDtos$ChatMessageDto(cm.id, u.name, cm.text, cm.createdAt)
            FROM ChatMessage cm
            JOIN com.krikbuzz.live.user.User u ON u.id = cm.userId
            WHERE cm.matchId = :matchId
              AND cm.moderationStatus = 'APPROVED'
              AND (cm.createdAt < :beforeCreatedAt OR (cm.createdAt = :beforeCreatedAt AND cm.id < :beforeId))
            ORDER BY cm.createdAt DESC, cm.id DESC
            """)
    List<ChatMessageDto> findApprovedBefore(
            @Param("matchId") String matchId,
            @Param("beforeCreatedAt") Instant beforeCreatedAt,
            @Param("beforeId") UUID beforeId,
            Pageable pageable
    );
}
