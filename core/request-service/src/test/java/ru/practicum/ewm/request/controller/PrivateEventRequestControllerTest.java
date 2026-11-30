package ru.practicum.ewm.request.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import ru.practicum.ewm.api.exception.ConflictException;
import ru.practicum.ewm.request.dto.EventRequestStatusUpdateRequest;
import ru.practicum.ewm.request.dto.EventRequestStatusUpdateResult;
import ru.practicum.ewm.request.dto.ParticipationRequestDto;
import ru.practicum.ewm.request.model.RequestStatus;
import ru.practicum.ewm.request.service.EventRequestService;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(PrivateEventRequestController.class)
class PrivateEventRequestControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private EventRequestService requestService;

    private final ParticipationRequestDto requestDto = ParticipationRequestDto.builder()
            .id(1L)
            .created(LocalDateTime.now())
            .event(1L)
            .requester(2L)
            .status(RequestStatus.PENDING)
            .build();

    @Test
    void getEventParticipantsShouldReturnRequests() throws Exception {
        when(requestService.getEventParticipants(1L, 1L)).thenReturn(List.of(requestDto));

        mockMvc.perform(get("/users/1/events/1/requests"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(1L))
                .andExpect(jsonPath("$[0].event").value(1L))
                .andExpect(jsonPath("$[0].requester").value(2L))
                .andExpect(jsonPath("$[0].status").value("PENDING"));
    }

    @Test
    void changeRequestStatusShouldReturnResult() throws Exception {
        ParticipationRequestDto confirmed = ParticipationRequestDto.builder()
                .id(1L)
                .event(1L)
                .requester(2L)
                .status(RequestStatus.CONFIRMED)
                .build();
        when(requestService.changeRequestStatus(eq(1L), eq(1L), any(EventRequestStatusUpdateRequest.class)))
                .thenReturn(EventRequestStatusUpdateResult.builder()
                        .confirmedRequests(List.of(confirmed))
                        .rejectedRequests(List.of())
                        .build());

        mockMvc.perform(patch("/users/1/events/1/requests")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new EventRequestStatusUpdateRequest(
                                List.of(1L), "CONFIRMED"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.confirmedRequests[0].status").value("CONFIRMED"))
                .andExpect(jsonPath("$.rejectedRequests").isEmpty());
    }

    @Test
    void changeRequestStatusWithEmptyIdsShouldReturnBadRequest() throws Exception {
        mockMvc.perform(patch("/users/1/events/1/requests")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new EventRequestStatusUpdateRequest(
                                List.of(), "CONFIRMED"))))
                .andExpect(status().isBadRequest());

        verify(requestService, never()).changeRequestStatus(anyLong(), anyLong(), any());
    }

    @Test
    void changeRequestStatusWhenLimitReachedShouldReturnConflict() throws Exception {
        when(requestService.changeRequestStatus(eq(1L), eq(1L), any(EventRequestStatusUpdateRequest.class)))
                .thenThrow(new ConflictException("The participant limit has been reached"));

        mockMvc.perform(patch("/users/1/events/1/requests")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new EventRequestStatusUpdateRequest(
                                List.of(1L), "CONFIRMED"))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value("CONFLICT"));
    }
}
