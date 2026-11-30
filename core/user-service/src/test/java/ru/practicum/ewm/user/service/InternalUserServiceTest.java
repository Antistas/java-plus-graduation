package ru.practicum.ewm.user.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ru.practicum.ewm.api.dto.user.UserShortDto;
import ru.practicum.ewm.api.exception.NotFoundException;
import ru.practicum.ewm.user.model.User;
import ru.practicum.ewm.user.repository.UserRepository;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class InternalUserServiceTest {
    @Mock
    private UserRepository userRepository;
    @InjectMocks
    private InternalUserService userService;

    @Test
    void getUserShouldReturnShortDto() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(user(1L)));

        assertEquals(new UserShortDto(1L, "user1"), userService.getUser(1L));
    }

    @Test
    void getMissingUserShouldThrowNotFound() {
        when(userRepository.findById(9L)).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () -> userService.getUser(9L));
    }

    @Test
    void getUsersShouldLoadAllInOneQuery() {
        when(userRepository.findAllById(List.of(1L, 2L))).thenReturn(List.of(user(1L), user(2L)));

        assertEquals(2, userService.getUsers(List.of(1L, 2L)).size());
    }

    @Test
    void getUsersWithEmptyIdsShouldNotQueryDatabase() {
        assertTrue(userService.getUsers(List.of()).isEmpty());
        verifyNoInteractions(userRepository);
    }

    private User user(long id) {
        return User.builder().id(id).name("user" + id).email("user" + id + "@mail.ru").build();
    }
}
