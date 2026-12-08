package ru.practicum.ewm.api.client.fallback;

import org.junit.jupiter.api.Test;
import ru.practicum.ewm.api.exception.NotFoundException;
import ru.practicum.ewm.api.exception.ServiceUnavailableException;

import java.net.ConnectException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FallbackFactoriesTest {
    private final Throwable unavailable = new ConnectException("Connection refused");
    private final Throwable notFound = new NotFoundException("User with id=1 was not found");

    @Test
    void nonCriticalCallsShouldReturnEmptyDataWhenServiceUnavailable() {
        assertTrue(new RequestClientFallbackFactory().create(unavailable).getConfirmedCounts(List.of(1L)).isEmpty());
        assertTrue(new RatingClientFallbackFactory().create(unavailable).getRatings(List.of(1L)).isEmpty());
        assertTrue(new UserClientFallbackFactory().create(unavailable).getUsers(List.of(1L)).isEmpty());
    }

    @Test
    void criticalCallsShouldFailWithServiceUnavailable() {
        assertThrows(ServiceUnavailableException.class,
                () -> new UserClientFallbackFactory().create(unavailable).getUser(1L));
        assertThrows(ServiceUnavailableException.class,
                () -> new EventClientFallbackFactory().create(unavailable).getEvent(1L));
        // Участие нельзя подтвердить значением по умолчанию
        assertThrows(ServiceUnavailableException.class,
                () -> new RequestClientFallbackFactory().create(unavailable).hasConfirmedRequest(1L, 2L));
    }

    @Test
    void businessErrorsShouldBePropagated() {
        assertThrows(NotFoundException.class,
                () -> new UserClientFallbackFactory().create(notFound).getUser(1L));
        assertThrows(NotFoundException.class,
                () -> new UserClientFallbackFactory().create(notFound).getUsers(List.of(1L)));
    }
}
