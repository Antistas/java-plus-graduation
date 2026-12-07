package ru.practicum.ewm.api.client.fallback;

import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;
import ru.practicum.ewm.api.client.UserClient;
import ru.practicum.ewm.api.dto.user.UserShortDto;

import java.util.List;

@Slf4j
@Component
public class UserClientFallbackFactory implements FallbackFactory<UserClient> {

    @Override
    public UserClient create(Throwable cause) {
        return new UserClient() {
            @Override
            public UserShortDto getUser(Long userId) {
                // Проверка существования пользователя критична: без неё нельзя менять данные
                throw FallbackSupport.unavailable("user-service", cause);
            }

            @Override
            public List<UserShortDto> getUsers(List<Long> ids) {
                FallbackSupport.rethrowBusinessError(cause);
                log.warn("user-service is unavailable, initiators will be returned without names: {}",
                        cause.toString());
                return List.of();
            }
        };
    }
}
