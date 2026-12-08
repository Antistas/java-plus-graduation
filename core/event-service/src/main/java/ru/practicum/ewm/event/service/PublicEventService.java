package ru.practicum.ewm.event.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.practicum.ewm.api.dto.event.EventState;
import ru.practicum.ewm.api.exception.BadRequestException;
import ru.practicum.ewm.api.exception.NotFoundException;
import ru.practicum.ewm.api.util.OffsetPageRequest;
import ru.practicum.ewm.event.dto.EventFullDto;
import ru.practicum.ewm.event.dto.EventShortDto;
import ru.practicum.ewm.event.model.Event;
import ru.practicum.ewm.event.repository.EventRepository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
@Transactional(readOnly = true)
public class PublicEventService {
    private static final DateTimeFormatter FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final LocalDateTime MAX_DATE = LocalDateTime.of(9999, 12, 31, 23, 59, 59);

    private final EventRepository eventRepository;
    private final EventEnricher eventEnricher;

    /**
     * Просмотры больше не считаются отдельным показателем, поэтому VIEWS (значение из
     * спецификации API) и RATING сортируют одинаково: по рейтингу от большего к меньшему.
     */
    public enum EventSort {
        EVENT_DATE,
        VIEWS,
        RATING
    }

    public List<EventShortDto> getEvents(
            String text,
            List<Long> categories,
            Boolean paid,
            String rangeStart,
            String rangeEnd,
            boolean onlyAvailable,
            String sort,
            int from,
            int size
    ) {
        validatePage(from, size);

        LocalDateTime start = parseDate(rangeStart, false);
        LocalDateTime end = parseDate(rangeEnd, true);

        if (start == null) {
            start = LocalDateTime.now();
        }
        if (end != null && start.isAfter(end)) {
            throw new BadRequestException("rangeStart must be before rangeEnd");
        }
        if (end == null) {
            end = MAX_DATE;
        }

        EventSort eventSort;
        try {
            eventSort = sort == null ? EventSort.EVENT_DATE : EventSort.valueOf(sort);
        } catch (IllegalArgumentException exception) {
            throw new BadRequestException("Unknown sort value: " + sort);
        }

        boolean textEmpty = text == null || text.isBlank();
        String normalizedText = textEmpty ? "" : text.toLowerCase(Locale.ROOT);
        boolean categoriesEmpty = categories == null || categories.isEmpty();
        List<Long> categoryIds = categoriesEmpty ? List.of(-1L) : categories;

        // Фильтр по доступности и сортировка по рейтингу требуют данных других сервисов,
        // поэтому в этих случаях страница выбирается в памяти, а не в БД
        boolean sortByRating = eventSort != EventSort.EVENT_DATE;
        boolean pageInMemory = onlyAvailable || sortByRating;
        Pageable pageable = pageInMemory
                ? Pageable.unpaged()
                : new OffsetPageRequest(from, size, Sort.unsorted());

        List<Event> events = eventRepository.findPublicEvents(
                EventState.PUBLISHED,
                normalizedText,
                textEmpty,
                categoryIds,
                categoriesEmpty,
                Boolean.TRUE.equals(paid),
                paid == null,
                start,
                end,
                pageable
        );

        Map<Long, Long> confirmedRequests = eventEnricher.getConfirmedRequests(events);
        if (onlyAvailable) {
            events = events.stream()
                    .filter(event -> event.getParticipantLimit() == 0
                            || confirmedRequests.getOrDefault(event.getId(), 0L) < event.getParticipantLimit())
                    .toList();
        }

        Map<Long, Double> ratings = null;
        if (sortByRating) {
            Map<Long, Double> eventRatings = eventEnricher.getRatings(events);
            ratings = eventRatings;
            events = events.stream()
                    .sorted(Comparator
                            .<Event>comparingDouble(event -> eventRatings.getOrDefault(event.getId(), 0.0))
                            .reversed()
                            .thenComparing(Event::getId))
                    .toList();
        }

        if (pageInMemory) {
            events = page(events, from, size);
        }

        return eventEnricher.toShortDtos(
                events,
                confirmedRequests,
                ratings != null ? ratings : eventEnricher.getRatings(events)
        );
    }

    public EventFullDto getEvent(long eventId) {
        Event event = eventRepository.findByIdAndState(eventId, EventState.PUBLISHED)
                .orElseThrow(() -> new NotFoundException("Event id=" + eventId + " was not found"));

        return eventEnricher.toFullDto(event);
    }

    private LocalDateTime parseDate(String value, boolean endOfDay) {
        if (value == null) {
            return null;
        }

        try {
            return LocalDateTime.parse(value, FORMATTER);
        } catch (DateTimeParseException exception) {
            try {
                LocalDate date = LocalDate.parse(value);
                return endOfDay ? date.atTime(LocalTime.MAX) : date.atStartOfDay();
            } catch (DateTimeParseException ignored) {
                throw new BadRequestException(
                        "Invalid date format: " + value
                                + ". Expected yyyy-MM-dd or yyyy-MM-dd HH:mm:ss"
                );
            }
        }
    }

    private void validatePage(int from, int size) {
        if (from < 0 || size < 1) {
            throw new BadRequestException("from must be >= 0 and size must be > 0");
        }
    }

    private <T> List<T> page(List<T> values, int from, int size) {
        if (from >= values.size()) {
            return List.of();
        }
        return values.subList(from, Math.min(from + size, values.size()));
    }
}
