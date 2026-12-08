package ru.practicum.ewm.api.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import ru.practicum.ewm.api.client.fallback.RequestClientFallbackFactory;

import java.util.List;
import java.util.Map;

/**
 * Внутренний API request-service.
 */
@FeignClient(name = "request-service", contextId = "requestClient",
        fallbackFactory = RequestClientFallbackFactory.class)
public interface RequestClient {

    /**
     * Число подтверждённых заявок по списку событий одним запросом.
     * Список id передаётся в теле, чтобы не упираться в длину URL.
     * События без подтверждённых заявок в ответ не попадают.
     */
    @PostMapping("/internal/requests/confirmed-counts")
    Map<Long, Long> getConfirmedCounts(@RequestBody List<Long> eventIds);

    /**
     * Есть ли у пользователя подтверждённая заявка на событие, то есть посетил ли он его.
     * Если сервис недоступен, ответить нельзя, поэтому выбрасывается ServiceUnavailableException.
     */
    @GetMapping("/internal/requests/users/{userId}/events/{eventId}/confirmed")
    boolean hasConfirmedRequest(@PathVariable("userId") long userId, @PathVariable("eventId") long eventId);
}
