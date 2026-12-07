package ru.practicum.ewm.event.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.practicum.ewm.api.client.UserClient;
import ru.practicum.ewm.api.dto.event.EventState;
import ru.practicum.ewm.api.dto.user.UserShortDto;
import ru.practicum.ewm.api.exception.BadRequestException;
import ru.practicum.ewm.api.exception.ConflictException;
import ru.practicum.ewm.api.exception.NotFoundException;
import ru.practicum.ewm.api.exception.ServiceUnavailableException;
import ru.practicum.ewm.api.util.OffsetPageRequest;
import ru.practicum.ewm.event.category.model.Category;
import ru.practicum.ewm.event.category.repository.CategoryRepository;
import ru.practicum.ewm.event.dto.EventFullDto;
import ru.practicum.ewm.event.dto.EventShortDto;
import ru.practicum.ewm.event.dto.NewEventDto;
import ru.practicum.ewm.event.dto.UpdateEventUserRequest;
import ru.practicum.ewm.event.mapper.EventMapper;
import ru.practicum.ewm.event.model.Event;
import ru.practicum.ewm.event.repository.EventRepository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * События, добавленные текущим пользователем.
 * Заявки на участие в них обслуживает request-service.
 */
@Service
@Slf4j
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PrivateEventService {
    private static final long MIN_HOURS_BEFORE_EVENT = 2;

    private final EventRepository eventRepository;
    private final CategoryRepository categoryRepository;
    private final UserClient userClient;
    private final EventEnricher eventEnricher;

    public List<EventShortDto> getEvents(Long userId, int from, int size) {
        log.info("Getting events for user with id: {}", userId);

        checkUserIfAvailable(userId);

        List<Event> events = eventRepository.findAllByInitiatorId(
                userId, new OffsetPageRequest(from, size, Sort.by("id")));
        return eventEnricher.toShortDtos(events, false);
    }

    @Transactional
    public EventFullDto createEvent(Long userId, NewEventDto newEventDto) {
        log.info("Creating new event for user: {}", userId);

        // Без user-service нельзя убедиться, что инициатор существует: 404 или 503
        UserShortDto initiator = userClient.getUser(userId);
        Category category = checkCategoryExists(newEventDto.getCategory());

        if (newEventDto.getEventDate().isBefore(LocalDateTime.now().plusHours(MIN_HOURS_BEFORE_EVENT))) {
            throw new BadRequestException("Event date must be at least 2 hours from now");
        }

        Event saved = eventRepository.save(EventMapper.toEntity(newEventDto, category, userId));
        log.info("Event created with id: {}", saved.getId());

        // Новое событие: заявок, просмотров и оценок ещё нет
        return EventMapper.toEventFullDto(saved, initiator, 0L, 0L, 0L);
    }

    public EventFullDto getEventById(Long userId, Long eventId) {
        log.info("Getting event {} for user {}", eventId, userId);

        checkUserIfAvailable(userId);
        return eventEnricher.toFullDto(findOwnEvent(userId, eventId), false);
    }

    @Transactional
    public EventFullDto updateEvent(Long userId, Long eventId, UpdateEventUserRequest updateRequest) {
        log.info("Updating event {} for user {}", eventId, userId);

        checkUserIfAvailable(userId);
        Event event = findOwnEvent(userId, eventId);

        if (event.getState() == EventState.PUBLISHED) {
            throw new ConflictException("Only pending or canceled events can be changed");
        }

        if (updateRequest.getEventDate() != null
                && updateRequest.getEventDate().isBefore(LocalDateTime.now().plusHours(MIN_HOURS_BEFORE_EVENT))) {
            throw new BadRequestException("Event date must be at least 2 hours from now");
        }

        if (updateRequest.getStateAction() != null) {
            switch (updateRequest.getStateAction()) {
                case "SEND_TO_REVIEW" -> event.setState(EventState.PENDING);
                case "CANCEL_REVIEW" -> event.setState(EventState.CANCELED);
                default -> throw new BadRequestException("Unknown state action: " + updateRequest.getStateAction());
            }
        }

        Category category = updateRequest.getCategory() == null
                ? null
                : checkCategoryExists(updateRequest.getCategory());
        EventMapper.updateEventFromRequest(event, updateRequest, category);

        Event updated = eventRepository.save(event);
        log.info("Event {} updated", eventId);
        return eventEnricher.toFullDto(updated, false);
    }

    private Event findOwnEvent(Long userId, Long eventId) {
        return eventRepository.findByIdAndInitiatorId(eventId, userId)
                .orElseThrow(() -> new NotFoundException("Event with id=" + eventId + " was not found"));
    }

    /**
     * Для чтения и изменения своих событий проверка пользователя не критична:
     * события выбираются по initiatorId, и чужой или несуществующий пользователь
     * всё равно получит пустой результат или 404. Поэтому при недоступности
     * user-service запрос не блокируется.
     */
    private void checkUserIfAvailable(Long userId) {
        try {
            userClient.getUser(userId);
        } catch (ServiceUnavailableException exception) {
            log.warn("user-service is unavailable, skip check of user {}", userId);
        }
    }

    private Category checkCategoryExists(Long categoryId) {
        return categoryRepository.findById(categoryId)
                .orElseThrow(() -> new NotFoundException("Category with id=" + categoryId + " was not found"));
    }
}
