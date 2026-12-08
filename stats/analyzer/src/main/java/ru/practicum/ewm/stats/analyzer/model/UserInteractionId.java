package ru.practicum.ewm.stats.analyzer.model;

import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * Составной ключ {@link UserInteraction}.
 */
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode
public class UserInteractionId implements Serializable {
    private Long userId;
    private Long eventId;
}
