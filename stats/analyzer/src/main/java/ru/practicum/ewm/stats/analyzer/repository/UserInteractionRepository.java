package ru.practicum.ewm.stats.analyzer.repository;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;
import ru.practicum.ewm.stats.analyzer.model.UserInteraction;
import ru.practicum.ewm.stats.analyzer.model.UserInteractionId;

import java.time.Instant;
import java.util.Collection;
import java.util.List;

public interface UserInteractionRepository extends JpaRepository<UserInteraction, UserInteractionId> {

    /**
     * Сохраняет действие атомарно: вес и время только растут. Повторная обработка
     * сообщения или сообщение с меньшим весом ничего не меняют.
     */
    @Transactional
    @Modifying
    @Query(value = """
            INSERT INTO user_interactions (user_id, event_id, weight, updated_at)
            VALUES (:userId, :eventId, :weight, :updatedAt)
            ON CONFLICT (user_id, event_id) DO UPDATE SET
                weight = GREATEST(user_interactions.weight, EXCLUDED.weight),
                updated_at = GREATEST(user_interactions.updated_at, EXCLUDED.updated_at)
            """, nativeQuery = true)
    void upsert(@Param("userId") long userId,
                @Param("eventId") long eventId,
                @Param("weight") double weight,
                @Param("updatedAt") Instant updatedAt);

    List<UserInteraction> findAllByUserId(Long userId);

    /**
     * Недавние взаимодействия пользователя, от новых к старым.
     */
    List<UserInteraction> findByUserIdOrderByUpdatedAtDesc(Long userId, Pageable pageable);

    List<UserInteraction> findByUserIdAndEventIdIn(Long userId, Collection<Long> eventIds);

    @Query("""
            SELECT i.eventId AS eventId, SUM(i.weight) AS total
            FROM UserInteraction i
            WHERE i.eventId IN :eventIds
            GROUP BY i.eventId
            """)
    List<EventWeightSum> sumWeightsByEventIds(@Param("eventIds") Collection<Long> eventIds);
}
