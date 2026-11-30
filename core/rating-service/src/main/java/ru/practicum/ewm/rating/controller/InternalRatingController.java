package ru.practicum.ewm.rating.controller;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.RestController;
import ru.practicum.ewm.api.client.RatingClient;
import ru.practicum.ewm.rating.service.EventRatingService;

import java.util.List;
import java.util.Map;

/**
 * Внутренний API для других микросервисов. Наружу через шлюз не публикуется.
 * Пути и параметры наследуются из контракта {@link RatingClient}.
 */
@Slf4j
@RestController
@RequiredArgsConstructor
public class InternalRatingController implements RatingClient {
    private final EventRatingService ratingService;

    @Override
    public Map<Long, Long> getRatings(List<Long> eventIds) {
        log.debug("INTERNAL: POST /internal/ratings/sums | eventIds={}", eventIds);
        return ratingService.getRatings(eventIds);
    }
}
