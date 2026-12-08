package ru.practicum.ewm.stats.analyzer.grpc;

import io.grpc.Status;
import io.grpc.stub.StreamObserver;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.devh.boot.grpc.server.service.GrpcService;
import ru.practicum.ewm.stats.analyzer.service.RecommendationService;
import ru.practicum.ewm.stats.analyzer.service.RecommendedEvent;
import ru.practicum.ewm.stats.proto.InteractionsCountRequestProto;
import ru.practicum.ewm.stats.proto.RecommendationsControllerGrpc;
import ru.practicum.ewm.stats.proto.RecommendedEventProto;
import ru.practicum.ewm.stats.proto.SimilarEventsRequestProto;
import ru.practicum.ewm.stats.proto.UserPredictionsRequestProto;

import java.util.List;
import java.util.function.Supplier;

/**
 * gRPC-API рекомендаций: каждый метод возвращает поток мероприятий с оценкой.
 */
@Slf4j
@GrpcService
@RequiredArgsConstructor
public class RecommendationsGrpcService extends RecommendationsControllerGrpc.RecommendationsControllerImplBase {
    private final RecommendationService recommendationService;

    @Override
    public void getRecommendationsForUser(UserPredictionsRequestProto request,
                                          StreamObserver<RecommendedEventProto> responseObserver) {
        respond(responseObserver, () -> recommendationService.getRecommendationsForUser(
                request.getUserId(), request.getMaxResults()));
    }

    @Override
    public void getSimilarEvents(SimilarEventsRequestProto request,
                                 StreamObserver<RecommendedEventProto> responseObserver) {
        respond(responseObserver, () -> recommendationService.getSimilarEvents(
                request.getEventId(), request.getUserId(), request.getMaxResults()));
    }

    @Override
    public void getInteractionsCount(InteractionsCountRequestProto request,
                                     StreamObserver<RecommendedEventProto> responseObserver) {
        respond(responseObserver, () -> recommendationService.getInteractionsCount(request.getEventIdList()));
    }

    private void respond(StreamObserver<RecommendedEventProto> responseObserver,
                         Supplier<List<RecommendedEvent>> query) {
        try {
            for (RecommendedEvent event : query.get()) {
                responseObserver.onNext(RecommendedEventProto.newBuilder()
                        .setEventId(event.eventId())
                        .setScore(event.score())
                        .build());
            }
            responseObserver.onCompleted();
        } catch (RuntimeException exception) {
            log.error("Failed to build recommendations", exception);
            responseObserver.onError(Status.INTERNAL
                    .withDescription(exception.getMessage())
                    .withCause(exception)
                    .asRuntimeException());
        }
    }
}
