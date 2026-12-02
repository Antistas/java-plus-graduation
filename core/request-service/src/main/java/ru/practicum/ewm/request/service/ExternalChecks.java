package ru.practicum.ewm.request.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import ru.practicum.ewm.api.client.EventClient;
import ru.practicum.ewm.api.client.UserClient;
import ru.practicum.ewm.api.dto.event.EventInternalDto;
import ru.practicum.ewm.api.exception.NotFoundException;
import ru.practicum.ewm.api.exception.ServiceUnavailableException;

/**
 * Проверки, требующие данных других сервисов.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ExternalChecks {
    private final UserClient userClient;
    private final EventClient eventClient;

    /**
     * Пользователь должен существовать. Если user-service недоступен — 503.
     */
    public void requireUser(Long userId) {
        userClient.getUser(userId);
    }

    /**
     * Проверка пользователя для операций чтения: при недоступности user-service
     * запрос не блокируется — несуществующий пользователь всё равно получит пустой список.
     */
    public void checkUserIfAvailable(Long userId) {
        try {
            userClient.getUser(userId);
        } catch (ServiceUnavailableException exception) {
            log.warn("user-service is unavailable, skip check of user {}", userId);
        }
    }

    public EventInternalDto requireEvent(Long eventId) {
        return eventClient.getEvent(eventId);
    }

    /**
     * Событие должно существовать и принадлежать пользователю.
     */
    public EventInternalDto requireOwnEvent(Long userId, Long eventId) {
        EventInternalDto event = eventClient.getEvent(eventId);
        if (!event.initiatorId().equals(userId)) {
            throw new NotFoundException("Event with id=" + eventId + " was not found");
        }
        return event;
    }
}
