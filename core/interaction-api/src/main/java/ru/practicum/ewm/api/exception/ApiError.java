package ru.practicum.ewm.api.exception;

public record ApiError(String status, String reason, String message, String timestamp) {
}
