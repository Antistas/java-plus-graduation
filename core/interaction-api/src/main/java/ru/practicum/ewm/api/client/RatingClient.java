package ru.practicum.ewm.api.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import ru.practicum.ewm.api.client.fallback.RatingClientFallbackFactory;

import java.util.List;
import java.util.Map;

/**
 * Внутренний API rating-service.
 */
@FeignClient(name = "rating-service", contextId = "ratingClient",
        fallbackFactory = RatingClientFallbackFactory.class)
public interface RatingClient {

    /**
     * Рейтинг (лайки минус дизлайки) по списку событий одним запросом.
     * События без оценок в ответ не попадают.
     */
    @PostMapping("/internal/ratings/sums")
    Map<Long, Long> getRatings(@RequestBody List<Long> eventIds);
}
