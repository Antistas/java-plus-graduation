package ru.practicum.ewm.api.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import ru.practicum.ewm.api.client.fallback.UserClientFallbackFactory;
import ru.practicum.ewm.api.dto.user.UserShortDto;

import java.util.List;

/**
 * Внутренний API user-service.
 */
@FeignClient(name = "user-service", contextId = "userClient", fallbackFactory = UserClientFallbackFactory.class)
public interface UserClient {

    /**
     * Пользователь по id; 404, если его нет.
     */
    @GetMapping("/internal/users/{userId}")
    UserShortDto getUser(@PathVariable("userId") Long userId);

    /**
     * Пользователи по списку id; отсутствующие id просто не попадают в ответ.
     */
    @GetMapping("/internal/users")
    List<UserShortDto> getUsers(@RequestParam("ids") List<Long> ids);
}
