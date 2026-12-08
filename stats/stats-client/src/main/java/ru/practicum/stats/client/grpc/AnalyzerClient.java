package ru.practicum.stats.client.grpc;

import io.grpc.StatusRuntimeException;
import net.devh.boot.grpc.client.inject.GrpcClient;
import ru.practicum.ewm.stats.proto.InteractionsCountRequestProto;
import ru.practicum.ewm.stats.proto.RecommendationsControllerGrpc;
import ru.practicum.ewm.stats.proto.RecommendedEventProto;
import ru.practicum.ewm.stats.proto.SimilarEventsRequestProto;
import ru.practicum.ewm.stats.proto.UserPredictionsRequestProto;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

/**
 * Запрашивает рекомендации у сервиса Analyzer по gRPC.
 * Адрес сервиса берётся из Eureka (grpc.client.analyzer.address).
 *
 * <p>Поток ответа читается целиком внутри метода, поэтому ошибка сервиса приходит сразу
 * как {@link StatsClientException}, а не при обходе возвращённого потока.
 */
public class AnalyzerClient {
    private static final long DEADLINE_SECONDS = 5;

    @GrpcClient("analyzer")
    private RecommendationsControllerGrpc.RecommendationsControllerBlockingStub client;

    /**
     * Рекомендации для пользователя с предсказанной оценкой, от лучшей к худшей.
     */
    public Stream<RecommendedEventProto> getRecommendationsForUser(long userId, int maxResults) {
        UserPredictionsRequestProto request = UserPredictionsRequestProto.newBuilder()
                .setUserId(userId)
                .setMaxResults(maxResults)
                .build();
        return read("recommendations for user " + userId,
                () -> stub().getRecommendationsForUser(request));
    }

    /**
     * Мероприятия, похожие на указанное, с которыми пользователь не взаимодействовал,
     * с коэффициентом сходства, от самого похожего.
     */
    public Stream<RecommendedEventProto> getSimilarEvents(long eventId, long userId, int maxResults) {
        SimilarEventsRequestProto request = SimilarEventsRequestProto.newBuilder()
                .setEventId(eventId)
                .setUserId(userId)
                .setMaxResults(maxResults)
                .build();
        return read("similar events for event " + eventId,
                () -> stub().getSimilarEvents(request));
    }

    /**
     * Сумма максимальных весов действий пользователей по каждому из мероприятий.
     */
    public Stream<RecommendedEventProto> getInteractionsCount(Collection<Long> eventIds) {
        InteractionsCountRequestProto request = InteractionsCountRequestProto.newBuilder()
                .addAllEventId(eventIds)
                .build();
        return read("interactions count", () -> stub().getInteractionsCount(request));
    }

    /**
     * Рейтинг мероприятий (сумма весов взаимодействий): идентификатор мероприятия → рейтинг.
     */
    public Map<Long, Double> getRatings(Collection<Long> eventIds) {
        if (eventIds.isEmpty()) {
            return Map.of();
        }
        Map<Long, Double> ratings = new HashMap<>();
        getInteractionsCount(eventIds).forEach(event -> ratings.put(event.getEventId(), event.getScore()));
        return ratings;
    }

    private RecommendationsControllerGrpc.RecommendationsControllerBlockingStub stub() {
        return client.withDeadlineAfter(DEADLINE_SECONDS, TimeUnit.SECONDS);
    }

    private Stream<RecommendedEventProto> read(String description, IteratorCall call) {
        try {
            Iterator<RecommendedEventProto> iterator = call.execute();
            List<RecommendedEventProto> events = new ArrayList<>();
            iterator.forEachRemaining(events::add);
            return events.stream();
        } catch (StatusRuntimeException exception) {
            throw new StatsClientException("Unable to get " + description + " from analyzer", exception);
        }
    }

    @FunctionalInterface
    private interface IteratorCall {
        Iterator<RecommendedEventProto> execute();
    }
}
