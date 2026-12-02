package ru.practicum.ewm.api.dto.event;

/**
 * Минимальные сведения о событии, которые нужны другим сервисам
 * (проверка владельца, статуса и лимита участников).
 */
public record EventInternalDto(
        Long id,
        Long initiatorId,
        EventState state,
        Integer participantLimit,
        Boolean requestModeration) {
}
