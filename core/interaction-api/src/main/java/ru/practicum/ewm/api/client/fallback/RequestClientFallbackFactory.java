package ru.practicum.ewm.api.client.fallback;

import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;
import ru.practicum.ewm.api.client.RequestClient;

import java.util.List;
import java.util.Map;

@Slf4j
@Component
public class RequestClientFallbackFactory implements FallbackFactory<RequestClient> {

    @Override
    public RequestClient create(Throwable cause) {
        return new RequestClient() {
            @Override
            public Map<Long, Long> getConfirmedCounts(List<Long> eventIds) {
                FallbackSupport.rethrowBusinessError(cause);
                log.warn("request-service is unavailable, confirmedRequests = 0: {}", cause.toString());
                return Map.of();
            }

            @Override
            public boolean hasConfirmedRequest(long userId, long eventId) {
                // Подтверждение участия нельзя подменить значением по умолчанию
                throw FallbackSupport.unavailable("request-service", cause);
            }
        };
    }
}
