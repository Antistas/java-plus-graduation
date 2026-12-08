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
 * Максимальный вес действий пользователя с мероприятием и время последнего действия.
 */
@Entity
@Table(name = "user_interactions")
@IdClass(UserInteractionId.class)
@Getter
@Setter
@NoArgsConstructor
public class UserInteraction {
    @Id
    private Long userId;

    @Id
    private Long eventId;

    private double weight;

    private Instant updatedAt;
}
