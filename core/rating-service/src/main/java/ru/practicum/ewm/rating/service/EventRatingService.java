package ru.practicum.ewm.rating.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.practicum.ewm.api.client.EventClient;
import ru.practicum.ewm.api.client.UserClient;
import ru.practicum.ewm.rating.dto.EventRatingSum;
import ru.practicum.ewm.rating.model.EventRating;
import ru.practicum.ewm.rating.repository.EventRatingRepository;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class EventRatingService {
    private static final short LIKE = 1;
    private static final short DISLIKE = -1;

    private final EventRatingRepository ratingRepository;
    private final UserClient userClient;
    private final EventClient eventClient;

    @Transactional
    public void toggleLike(Long userId, Long eventId) {
        toggle(userId, eventId, LIKE);
    }

    @Transactional
    public void toggleDislike(Long userId, Long eventId) {
        toggle(userId, eventId, DISLIKE);
    }

    /**
     * Рейтинг событий одним запросом к БД. Для событий без оценок значения в ответе нет.
     */
    public Map<Long, Long> getRatings(List<Long> eventIds) {
        if (eventIds == null || eventIds.isEmpty()) {
            return Map.of();
        }
        return ratingRepository.sumByEventIds(new LinkedHashSet<>(eventIds)).stream()
                .collect(Collectors.toMap(EventRatingSum::eventId, EventRatingSum::rating));
    }

    private void toggle(Long userId, Long eventId, short value) {
        // Оба вызова бросают NotFoundException (404), если пользователя или события нет
        userClient.getUser(userId);
        eventClient.getEvent(eventId);

        ratingRepository.findByEventIdAndUserId(eventId, userId)
                .ifPresentOrElse(current -> {
                    if (current.getRating() == value) {
                        ratingRepository.delete(current);
                    } else {
                        current.setRating(value);
                        ratingRepository.save(current);
                    }
                }, () -> ratingRepository.save(EventRating.builder()
                        .eventId(eventId)
                        .userId(userId)
                        .rating(value)
                        .build()));
    }
}
