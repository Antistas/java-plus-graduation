package ru.practicum.ewm.user.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.practicum.ewm.api.dto.user.UserShortDto;
import ru.practicum.ewm.api.exception.NotFoundException;
import ru.practicum.ewm.user.mapper.UserMapper;
import ru.practicum.ewm.user.repository.UserRepository;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class InternalUserService {
    private final UserRepository userRepository;

    public UserShortDto getUser(long userId) {
        return userRepository.findById(userId)
                .map(UserMapper::toUserShortDto)
                .orElseThrow(() -> new NotFoundException("User with id=" + userId + " was not found"));
    }

    public List<UserShortDto> getUsers(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        return userRepository.findAllById(ids).stream()
                .map(UserMapper::toUserShortDto)
                .toList();
    }
}
