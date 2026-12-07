package ru.practicum.ewm.event.compilation.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.practicum.ewm.event.compilation.dto.CompilationDto;
import ru.practicum.ewm.event.compilation.dto.NewCompilationDto;
import ru.practicum.ewm.event.compilation.dto.UpdateCompilationRequest;
import ru.practicum.ewm.event.service.EventEnricher;
import ru.practicum.ewm.api.exception.NotFoundException;
import ru.practicum.ewm.event.compilation.model.Compilation;
import ru.practicum.ewm.event.model.Event;
import ru.practicum.ewm.event.compilation.repository.CompilationRepository;
import ru.practicum.ewm.event.repository.EventRepository;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Transactional
public class AdminCompilationService {
    private final CompilationRepository compilationRepository;
    private final EventRepository eventRepository;
    private final EventEnricher eventEnricher;

    public CompilationDto createCompilation(NewCompilationDto request) {
        Compilation compilation = new Compilation();
        compilation.setTitle(request.title());
        compilation.setPinned(Boolean.TRUE.equals(request.pinned()));
        compilation.setEvents(loadEvents(request.events()));

        return toDto(compilationRepository.save(compilation));
    }

    public CompilationDto updateCompilation(long compilationId, UpdateCompilationRequest request) {
        Compilation compilation = findCompilation(compilationId);

        if (request.title() != null) {
            compilation.setTitle(request.title());
        }
        if (request.pinned() != null) {
            compilation.setPinned(request.pinned());
        }
        if (request.events() != null) {
            compilation.setEvents(loadEvents(request.events()));
        }

        return toDto(compilationRepository.save(compilation));
    }

    public void deleteCompilation(long compilationId) {
        compilationRepository.delete(findCompilation(compilationId));
    }

    private Compilation findCompilation(long compilationId) {
        return compilationRepository.findById(compilationId)
                .orElseThrow(() -> new NotFoundException(
                        "Compilation with id=" + compilationId + " was not found"));
    }

    private Set<Event> loadEvents(Set<Long> eventIds) {
        if (eventIds == null || eventIds.isEmpty()) {
            return new LinkedHashSet<>();
        }
        return new LinkedHashSet<>(eventRepository.findAllById(eventIds));
    }

    private CompilationDto toDto(Compilation compilation) {
        List<Event> events = List.copyOf(compilation.getEvents());
        return new CompilationDto(
                compilation.getId(),
                eventEnricher.toShortDtos(events, true),
                compilation.getPinned(),
                compilation.getTitle()
        );
    }
}
