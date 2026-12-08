package ru.practicum.stats.client.grpc;

import com.google.protobuf.Timestamp;
import io.grpc.StatusRuntimeException;
import net.devh.boot.grpc.client.inject.GrpcClient;
import ru.practicum.ewm.stats.proto.ActionTypeProto;
import ru.practicum.ewm.stats.proto.UserActionControllerGrpc;
import ru.practicum.ewm.stats.proto.UserActionProto;

import java.time.Instant;
import java.util.concurrent.TimeUnit;

/**
 * Отправляет действия пользователей в сервис Collector по gRPC.
 * Адрес сервиса берётся из Eureka (grpc.client.collector.address).
 *
 * <p>Если Collector недоступен, методы выбрасывают {@link StatsClientException}:
 * вызывающий код решает, должна ли ошибка прервать основную операцию.
 */
public class CollectorClient {
    private static final long DEADLINE_SECONDS = 5;

    @GrpcClient("collector")
    private UserActionControllerGrpc.UserActionControllerBlockingStub client;

    /** Просмотр страницы мероприятия. */
    public void sendView(long userId, long eventId) {
        send(userId, eventId, ActionTypeProto.ACTION_VIEW);
    }

    /** Заявка на участие в мероприятии. */
    public void sendRegister(long userId, long eventId) {
        send(userId, eventId, ActionTypeProto.ACTION_REGISTER);
    }

    /** Лайк мероприятию. */
    public void sendLike(long userId, long eventId) {
        send(userId, eventId, ActionTypeProto.ACTION_LIKE);
    }

    private void send(long userId, long eventId, ActionTypeProto actionType) {
        Instant now = Instant.now();
        UserActionProto request = UserActionProto.newBuilder()
                .setUserId(userId)
                .setEventId(eventId)
                .setActionType(actionType)
                .setTimestamp(Timestamp.newBuilder()
                        .setSeconds(now.getEpochSecond())
                        .setNanos(now.getNano())
                        .build())
                .build();
        try {
            client.withDeadlineAfter(DEADLINE_SECONDS, TimeUnit.SECONDS).collectUserAction(request);
        } catch (StatusRuntimeException exception) {
            throw new StatsClientException("Unable to send %s of user %d for event %d to collector"
                    .formatted(actionType, userId, eventId), exception);
        }
    }
}
