package ru.practicum.ewm.event.compilation.dto;

import ru.practicum.ewm.event.dto.EventShortDto;

import java.util.List;

public record CompilationDto(Long id, List<EventShortDto> events, Boolean pinned, String title) {
}
