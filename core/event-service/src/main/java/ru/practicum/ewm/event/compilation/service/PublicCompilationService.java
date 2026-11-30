package ru.practicum.ewm.event.compilation.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.practicum.ewm.api.dto.event.EventState;
import ru.practicum.ewm.api.exception.NotFoundException;
import ru.practicum.ewm.api.util.OffsetPageRequest;
import ru.practicum.ewm.event.compilation.dto.CompilationDto;
import ru.practicum.ewm.event.compilation.model.Compilation;
import ru.practicum.ewm.event.compilation.repository.CompilationRepository;
import ru.practicum.ewm.event.dto.EventShortDto;
import ru.practicum.ewm.event.model.Event;
import ru.practicum.ewm.event.service.EventEnricher;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PublicCompilationService {
    private final CompilationRepository compilationRepository;
    private final EventEnricher eventEnricher;

    public List<CompilationDto> getCompilations(Boolean pinned, int from, int size) {
        OffsetPageRequest page = new OffsetPageRequest(from, size, Sort.by("id"));
        List<Compilation> compilations = pinned == null
                ? compilationRepository.findAll(page).getContent()
                : compilationRepository.findByPinned(pinned, page).getContent();

        // События всех подборок страницы дополняются данными других сервисов одним пакетом
        Map<Long, Event> events = new LinkedHashMap<>();
        compilations.forEach(compilation -> publishedEvents(compilation)
                .forEach(event -> events.putIfAbsent(event.getId(), event)));
        Map<Long, EventShortDto> eventDtos = eventEnricher.toShortDtos(List.copyOf(events.values()), true)
                .stream()
                .collect(Collectors.toMap(EventShortDto::getId, Function.identity()));

        return compilations.stream()
                .map(compilation -> toDto(compilation, publishedEvents(compilation).stream()
                        .map(event -> eventDtos.get(event.getId()))
                        .filter(Objects::nonNull)
                        .toList()))
                .toList();
    }

    public CompilationDto getCompilation(long compilationId) {
        Compilation compilation = compilationRepository.findById(compilationId)
                .orElseThrow(() -> new NotFoundException("Compilation id=" + compilationId + " was not found"));
        return toDto(compilation, eventEnricher.toShortDtos(publishedEvents(compilation), true));
    }

    private List<Event> publishedEvents(Compilation compilation) {
        return compilation.getEvents().stream()
                .filter(event -> event.getState() == EventState.PUBLISHED)
                .toList();
    }

    private CompilationDto toDto(Compilation compilation, List<EventShortDto> events) {
        return new CompilationDto(compilation.getId(), events, compilation.getPinned(), compilation.getTitle());
    }
}
