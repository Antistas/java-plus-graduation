package ru.practicum.ewm.user.controller;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.RestController;
import ru.practicum.ewm.api.client.UserClient;
import ru.practicum.ewm.api.dto.user.UserShortDto;
import ru.practicum.ewm.user.service.InternalUserService;

import java.util.List;

/**
 * Внутренний API для других микросервисов. Наружу через шлюз не публикуется.
 * Пути и параметры наследуются из контракта {@link UserClient}.
 */
@Slf4j
@RestController
@RequiredArgsConstructor
public class InternalUserController implements UserClient {
    private final InternalUserService userService;

    @Override
    public UserShortDto getUser(Long userId) {
        log.debug("INTERNAL: GET /internal/users/{}", userId);
        return userService.getUser(userId);
    }

    @Override
    public List<UserShortDto> getUsers(List<Long> ids) {
        log.debug("INTERNAL: GET /internal/users?ids={}", ids);
        return userService.getUsers(ids);
    }
}
