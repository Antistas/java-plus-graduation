package ru.practicum.ewm.rating.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ru.practicum.ewm.api.client.EventClient;
import ru.practicum.ewm.api.client.UserClient;
import ru.practicum.ewm.api.exception.NotFoundException;
import ru.practicum.ewm.rating.dto.EventRatingSum;
import ru.practicum.ewm.rating.model.EventRating;
import ru.practicum.ewm.rating.repository.EventRatingRepository;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EventRatingServiceTest {
    @Mock
    private EventRatingRepository ratingRepository;
    @Mock
    private UserClient userClient;
    @Mock
    private EventClient eventClient;
    @InjectMocks
    private EventRatingService ratingService;

    @Test
    void likeShouldCreateRating() {
        when(ratingRepository.findByEventIdAndUserId(2L, 1L)).thenReturn(Optional.empty());

        ratingService.toggleLike(1L, 2L);

        verify(userClient).getUser(1L);
        verify(eventClient).getEvent(2L);
        verify(ratingRepository).save(any(EventRating.class));
    }

    @Test
    void repeatedLikeShouldDeleteRating() {
        EventRating current = rating((short) 1);
        when(ratingRepository.findByEventIdAndUserId(2L, 1L)).thenReturn(Optional.of(current));

        ratingService.toggleLike(1L, 2L);

        verify(ratingRepository).delete(current);
        verify(ratingRepository, never()).save(current);
    }

    @Test
    void dislikeShouldReplaceLike() {
        EventRating current = rating((short) 1);
        when(ratingRepository.findByEventIdAndUserId(2L, 1L)).thenReturn(Optional.of(current));

        ratingService.toggleDislike(1L, 2L);

        assertEquals((short) -1, current.getRating());
        verify(ratingRepository).save(current);
        verify(ratingRepository, never()).delete(current);
    }

    @Test
    void unknownUserShouldCauseNotFound() {
        when(userClient.getUser(900L)).thenThrow(new NotFoundException("User with id=900 was not found"));

        assertThrows(NotFoundException.class, () -> ratingService.toggleLike(900L, 2L));
        verifyNoInteractions(ratingRepository);
    }

    @Test
    void ratingsShouldBeLoadedInOneQuery() {
        when(ratingRepository.sumByEventIds(anyCollection()))
                .thenReturn(List.of(new EventRatingSum(1L, 2L), new EventRatingSum(2L, -1L)));

        assertEquals(Map.of(1L, 2L, 2L, -1L), ratingService.getRatings(List.of(1L, 2L, 3L)));
    }

    @Test
    void emptyIdsShouldNotQueryDatabase() {
        assertTrue(ratingService.getRatings(List.of()).isEmpty());
        verifyNoInteractions(ratingRepository);
    }

    private EventRating rating(short value) {
        return EventRating.builder().eventId(2L).userId(1L).rating(value).build();
    }
}
