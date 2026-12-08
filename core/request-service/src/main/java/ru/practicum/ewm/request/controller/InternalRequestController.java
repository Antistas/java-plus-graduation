package ru.practicum.ewm.request.controller;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.RestController;
import ru.practicum.ewm.api.client.RequestClient;
import ru.practicum.ewm.request.service.EventRequestService;

import java.util.List;
import java.util.Map;

/**
 * Внутренний API для других микросервисов. Наружу через шлюз не публикуется.
 * Пути и параметры наследуются из контракта {@link RequestClient}.
 */
@Slf4j
@RestController
@RequiredArgsConstructor
public class InternalRequestController implements RequestClient {
    private final EventRequestService requestService;

    @Override
    public Map<Long, Long> getConfirmedCounts(List<Long> eventIds) {
        log.debug("INTERNAL: POST /internal/requests/confirmed-counts | eventIds={}", eventIds);
        return requestService.getConfirmedCounts(eventIds);
    }

    @Override
    public boolean hasConfirmedRequest(long userId, long eventId) {
        log.debug("INTERNAL: GET /internal/requests/users/{}/events/{}/confirmed", userId, eventId);
        return requestService.hasConfirmedRequest(userId, eventId);
    }
}
