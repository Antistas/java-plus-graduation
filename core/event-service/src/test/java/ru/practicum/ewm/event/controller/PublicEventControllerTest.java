package ru.practicum.ewm.event.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;
import ru.practicum.ewm.api.exception.BadRequestException;
import ru.practicum.ewm.api.exception.NotFoundException;
import ru.practicum.ewm.event.dto.EventFullDto;
import ru.practicum.ewm.event.dto.EventShortDto;
import ru.practicum.ewm.event.service.EventRecommendationService;
import ru.practicum.ewm.event.service.PublicEventService;
import ru.practicum.stats.client.grpc.CollectorClient;
import ru.practicum.stats.client.grpc.StatsClientException;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(PublicEventController.class)
class PublicEventControllerTest {
    private static final String USER_ID_HEADER = "X-EWM-USER-ID";

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private PublicEventService eventService;

    @MockBean
    private EventRecommendationService recommendationService;

    @MockBean
    private CollectorClient collectorClient;

    @Test
    void getEventsReturnsEmptyListWithoutSendingViews() throws Exception {
        when(eventService.getEvents(isNull(), anyList(), isNull(), isNull(), isNull(),
                anyBoolean(), isNull(), anyInt(), anyInt())).thenReturn(List.of());

        mockMvc.perform(get("/events")
                        .param("categories", "1", "2")
                        .param("onlyAvailable", "true")
                        .param("from", "0")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));

        verifyNoInteractions(collectorClient);
    }

    @Test
    void getEventSendsViewOfUserFromHeader() throws Exception {
        when(eventService.getEvent(13L)).thenReturn(EventFullDto.builder().id(13L).rating(1.5).build());

        mockMvc.perform(get("/events/{id}", 13).header(USER_ID_HEADER, 7))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(13))
                .andExpect(jsonPath("$.rating").value(1.5));

        verify(collectorClient).sendView(7L, 13L);
    }

    @Test
    void getEventStillWorksWhenCollectorIsUnavailable() throws Exception {
        when(eventService.getEvent(13L)).thenReturn(EventFullDto.builder().id(13L).build());
        doThrow(new StatsClientException("collector is down", null))
                .when(collectorClient).sendView(anyLong(), anyLong());

        mockMvc.perform(get("/events/{id}", 13).header(USER_ID_HEADER, 7))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(13));
    }

    @Test
    void getEventReturnsNotFoundErrorAndDoesNotCountView() throws Exception {
        when(eventService.getEvent(any(Long.class)))
                .thenThrow(new NotFoundException("Event with id=13 was not found"));

        mockMvc.perform(get("/events/{id}", 13).header(USER_ID_HEADER, 7))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value("NOT_FOUND"))
                .andExpect(jsonPath("$.reason").value("The required object was not found."))
                .andExpect(jsonPath("$.message").value("Event with id=13 was not found"))
                .andExpect(jsonPath("$.timestamp").isString());

        verify(collectorClient, never()).sendView(anyLong(), anyLong());
    }

    @Test
    void getEventWithoutUserHeaderIsBadRequest() throws Exception {
        mockMvc.perform(get("/events/{id}", 13))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(collectorClient);
    }

    @Test
    void getRecommendationsUsesUserFromHeaderAndDefaultLimit() throws Exception {
        when(recommendationService.getRecommendations(7L, 10))
                .thenReturn(List.of(EventShortDto.builder().id(5L).rating(0.67).build()));

        mockMvc.perform(get("/events/recommendations").header(USER_ID_HEADER, 7))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(5))
                .andExpect(jsonPath("$[0].rating").value(0.67));
    }

    @Test
    void likeEventPassesUserAndEvent() throws Exception {
        mockMvc.perform(put("/events/{eventId}/like", 13).header(USER_ID_HEADER, 7))
                .andExpect(status().isOk());

        verify(recommendationService).like(7L, 13L);
    }

    @Test
    void likeOfNotAttendedEventIsBadRequest() throws Exception {
        doThrow(new BadRequestException("User id=7 has not attended event id=13 and cannot like it"))
                .when(recommendationService).like(7L, 13L);

        mockMvc.perform(put("/events/{eventId}/like", 13).header(USER_ID_HEADER, 7))
                .andExpect(status().isBadRequest());
    }
}
