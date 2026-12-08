package ru.practicum.ewm.request.controller;

import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import ru.practicum.ewm.request.dto.ParticipationRequestDto;
import ru.practicum.ewm.request.service.PrivateRequestService;
import ru.practicum.stats.client.grpc.CollectorClient;
import ru.practicum.stats.client.grpc.StatsClientException;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/users/{userId}/requests")
@RequiredArgsConstructor
@Validated
public class PrivateRequestController {
    private final PrivateRequestService requestService;
    private final CollectorClient collectorClient;

    @GetMapping
    public List<ParticipationRequestDto> getUserRequests(@PathVariable @Positive Long userId) {
        return requestService.getUserRequests(userId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ParticipationRequestDto addParticipationRequest(
            @PathVariable @Positive Long userId,
            @RequestParam @Positive Long eventId) {
        ParticipationRequestDto request = requestService.addParticipationRequest(userId, eventId);
        sendRegistration(userId, eventId);
        return request;
    }

    @PatchMapping("/{requestId}/cancel")
    public ParticipationRequestDto cancelRequest(
            @PathVariable @Positive Long userId,
            @PathVariable @Positive Long requestId) {
        return requestService.cancelRequest(userId, requestId);
    }

    /**
     * Заявка уже сохранена, поэтому недоступность Collector не должна её отменять:
     * ошибка только логируется.
     */
    private void sendRegistration(Long userId, Long eventId) {
        try {
            collectorClient.sendRegister(userId, eventId);
        } catch (StatsClientException exception) {
            log.warn("Unable to send registration of user {} for event {} to collector: {}",
                    userId, eventId, exception.toString());
        }
    }
}