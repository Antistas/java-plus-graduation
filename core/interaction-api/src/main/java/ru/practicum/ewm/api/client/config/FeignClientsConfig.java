package ru.practicum.ewm.api.client.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import feign.Retryer;
import feign.codec.ErrorDecoder;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.timelimiter.TimeLimiterConfig;
import org.springframework.cloud.circuitbreaker.resilience4j.Resilience4JCircuitBreakerFactory;
import org.springframework.cloud.circuitbreaker.resilience4j.Resilience4JConfigBuilder;
import org.springframework.cloud.client.circuitbreaker.Customizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import ru.practicum.ewm.api.exception.BadRequestException;
import ru.practicum.ewm.api.exception.ConflictException;
import ru.practicum.ewm.api.exception.NotFoundException;

import java.time.Duration;

/**
 * Общие настройки всех Feign-клиентов.
 */
@Configuration
public class FeignClientsConfig {
    private static final long RETRY_PERIOD_MS = 200L;
    private static final long RETRY_MAX_PERIOD_MS = 1000L;
    private static final int RETRY_MAX_ATTEMPTS = 3;
    private static final long TIME_LIMIT_SECONDS = 6L;
    private static final int SLIDING_WINDOW_SIZE = 10;
    private static final int MIN_NUMBER_OF_CALLS = 5;
    private static final float FAILURE_RATE_THRESHOLD = 50f;
    private static final long OPEN_STATE_SECONDS = 10L;

    @Bean
    public ErrorDecoder feignErrorDecoder(ObjectMapper objectMapper) {
        return new FeignErrorDecoder(objectMapper);
    }

    /**
     * Повтор вызова при сетевых ошибках (например, экземпляр сервиса
     * только что остановился, а реестр Eureka ещё не обновился).
     */
    @Bean
    public Retryer feignRetryer() {
        return new Retryer.Default(RETRY_PERIOD_MS, RETRY_MAX_PERIOD_MS, RETRY_MAX_ATTEMPTS);
    }

    /**
     * Базовые настройки circuit breaker для всех Feign-клиентов. Значения из
     * resilience4j.* в конфигурации (config-server) имеют приоритет над этими.
     * Бизнес-ошибки другого сервиса (404, 409, 400) не считаются его отказом.
     */
    @Bean
    public Customizer<Resilience4JCircuitBreakerFactory> defaultCircuitBreakerCustomizer() {
        return factory -> factory.configureDefault(id -> new Resilience4JConfigBuilder(id)
                .timeLimiterConfig(TimeLimiterConfig.custom()
                        .timeoutDuration(Duration.ofSeconds(TIME_LIMIT_SECONDS))
                        .build())
                .circuitBreakerConfig(CircuitBreakerConfig.custom()
                        .slidingWindowSize(SLIDING_WINDOW_SIZE)
                        .minimumNumberOfCalls(MIN_NUMBER_OF_CALLS)
                        .failureRateThreshold(FAILURE_RATE_THRESHOLD)
                        .waitDurationInOpenState(Duration.ofSeconds(OPEN_STATE_SECONDS))
                        .automaticTransitionFromOpenToHalfOpenEnabled(true)
                        .ignoreExceptions(NotFoundException.class, ConflictException.class,
                                BadRequestException.class)
                        .build())
                .build());
    }
}
