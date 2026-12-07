package ru.practicum.ewm.api.client.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import feign.FeignException;
import feign.Request;
import feign.Response;
import org.junit.jupiter.api.Test;
import ru.practicum.ewm.api.exception.BadRequestException;
import ru.practicum.ewm.api.exception.ConflictException;
import ru.practicum.ewm.api.exception.NotFoundException;

import java.nio.charset.StandardCharsets;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

class FeignErrorDecoderTest {
    private final FeignErrorDecoder decoder = new FeignErrorDecoder(new ObjectMapper());

    @Test
    void notFoundShouldBecomeNotFoundExceptionWithOriginalMessage() {
        Exception exception = decoder.decode("UserClient#getUser(Long)", response(404,
                "{\"status\":\"NOT_FOUND\",\"reason\":\"r\",\"message\":\"User with id=9 was not found\","
                        + "\"timestamp\":\"2026-01-01 00:00:00\"}"));

        assertInstanceOf(NotFoundException.class, exception);
        assertEquals("User with id=9 was not found", exception.getMessage());
    }

    @Test
    void conflictAndBadRequestShouldBeMapped() {
        assertInstanceOf(ConflictException.class, decoder.decode("key", response(409, "{}")));
        assertInstanceOf(BadRequestException.class, decoder.decode("key", response(400, "not json")));
    }

    @Test
    void serverErrorShouldBeLeftToDefaultDecoder() {
        assertInstanceOf(FeignException.class, decoder.decode("key", response(500, "")));
    }

    private Response response(int status, String body) {
        Request request = Request.create(Request.HttpMethod.GET, "http://service/internal", Map.of(),
                null, StandardCharsets.UTF_8, null);
        return Response.builder()
                .status(status)
                .reason("test")
                .request(request)
                .headers(Map.of())
                .body(body, StandardCharsets.UTF_8)
                .build();
    }
}
