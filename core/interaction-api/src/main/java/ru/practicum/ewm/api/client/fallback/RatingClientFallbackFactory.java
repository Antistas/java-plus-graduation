package ru.practicum.ewm.api.client.fallback;

import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;
import ru.practicum.ewm.api.client.RatingClient;

import java.util.List;
import java.util.Map;

@Slf4j
@Component
public class RatingClientFallbackFactory implements FallbackFactory<RatingClient> {

    @Override
    public RatingClient create(Throwable cause) {
        return new RatingClient() {
            @Override
            public Map<Long, Long> getRatings(List<Long> eventIds) {
                FallbackSupport.rethrowBusinessError(cause);
                log.warn("rating-service is unavailable, rating = 0: {}", cause.toString());
                return Map.of();
            }
        };
    }
}
