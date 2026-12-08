package ru.practicum.ewm.stats.analyzer.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;
import ru.practicum.ewm.stats.analyzer.model.EventSimilarity;
import ru.practicum.ewm.stats.analyzer.model.EventSimilarityId;

import java.time.Instant;
import java.util.Collection;
import java.util.List;

public interface EventSimilarityRepository extends JpaRepository<EventSimilarity, EventSimilarityId> {

    /**
     * Сохраняет или обновляет сходство пары. Более старое значение не затирает более новое.
     */
    @Transactional
    @Modifying
    @Query(value = """
            INSERT INTO event_similarities (event_a, event_b, score, updated_at)
            VALUES (:eventA, :eventB, :score, :updatedAt)
            ON CONFLICT (event_a, event_b) DO UPDATE SET
                score = EXCLUDED.score,
                updated_at = EXCLUDED.updated_at
            WHERE event_similarities.updated_at <= EXCLUDED.updated_at
            """, nativeQuery = true)
    void upsert(@Param("eventA") long eventA,
                @Param("eventB") long eventB,
                @Param("score") double score,
                @Param("updatedAt") Instant updatedAt);

    /**
     * Все пары, в которых участвует любое из указанных мероприятий.
     */
    @Query("SELECT s FROM EventSimilarity s WHERE s.eventA IN :eventIds OR s.eventB IN :eventIds")
    List<EventSimilarity> findAllByEventIds(@Param("eventIds") Collection<Long> eventIds);
}
