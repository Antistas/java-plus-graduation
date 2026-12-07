package ru.practicum.ewm.stats.collector.grpc;

import com.google.protobuf.Empty;
import io.grpc.Status;
import io.grpc.stub.StreamObserver;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.devh.boot.grpc.server.service.GrpcService;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerRecord;
import ru.practicum.ewm.stats.avro.UserActionAvro;
import ru.practicum.ewm.stats.collector.config.CollectorKafkaProperties;
import ru.practicum.ewm.stats.collector.mapper.UserActionMapper;
import ru.practicum.ewm.stats.proto.UserActionControllerGrpc;
import ru.practicum.ewm.stats.proto.UserActionProto;

/**
 * Принимает действия пользователей по gRPC и передаёт их в Kafka.
 * Ответ клиенту отправляется после подтверждения записи брокером.
 */
@Slf4j
@GrpcService
@RequiredArgsConstructor
public class UserActionGrpcService extends UserActionControllerGrpc.UserActionControllerImplBase {
    private final KafkaProducer<Long, UserActionAvro> producer;
    private final CollectorKafkaProperties kafkaProperties;

    @Override
    public void collectUserAction(UserActionProto request, StreamObserver<Empty> responseObserver) {
        UserActionAvro message;
        try {
            message = UserActionMapper.toAvro(request);
        } catch (IllegalArgumentException exception) {
            log.warn("Rejected user action: {}", exception.getMessage());
            responseObserver.onError(Status.INVALID_ARGUMENT
                    .withDescription(exception.getMessage())
                    .asRuntimeException());
            return;
        }

        try {
            producer.send(
                    new ProducerRecord<>(kafkaProperties.userActionsTopic(), message.getEventId(), message),
                    (metadata, exception) -> {
                        if (exception == null) {
                            responseObserver.onNext(Empty.getDefaultInstance());
                            responseObserver.onCompleted();
                        } else {
                            log.error("Failed to send user action {} to Kafka", message, exception);
                            responseObserver.onError(Status.UNAVAILABLE
                                    .withDescription("Unable to store user action")
                                    .withCause(exception)
                                    .asRuntimeException());
                        }
                    });
        } catch (RuntimeException exception) {
            log.error("Failed to send user action {} to Kafka", message, exception);
            responseObserver.onError(Status.INTERNAL
                    .withDescription(exception.getMessage())
                    .withCause(exception)
                    .asRuntimeException());
        }
    }
}
