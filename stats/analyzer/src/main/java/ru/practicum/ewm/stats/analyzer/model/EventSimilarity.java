package ru.practicum.ewm.stats.analyzer.model;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/**
 * Коэффициент сходства пары мероприятий. Идентификатор eventA всегда меньше eventB.
 */
@Entity
@Table(name = "event_similarities")
@IdClass(EventSimilarityId.class)
@Getter
@Setter
@NoArgsConstructor
public class EventSimilarity {
    @Id
    private Long eventA;

    @Id
    private Long eventB;

    private double score;

    private Instant updatedAt;
}
