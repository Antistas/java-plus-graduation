package ru.practicum.ewm.event.controller;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.RestController;
import ru.practicum.ewm.api.client.EventClient;
import ru.practicum.ewm.api.dto.event.EventInternalDto;
import ru.practicum.ewm.event.service.InternalEventService;

/**
 * Внутренний API для других микросервисов. Наружу через шлюз не публикуется.
 * Пути и параметры наследуются из контракта {@link EventClient}.
 */
@Slf4j
@RestController
@RequiredArgsConstructor
public class InternalEventController implements EventClient {
    private final InternalEventService eventService;

    @Override
    public EventInternalDto getEvent(Long eventId) {
        log.debug("INTERNAL: GET /internal/events/{}", eventId);
        return eventService.getEvent(eventId);
    }
}
