package ru.practicum.stats.client.grpc;

import com.google.protobuf.Empty;
import io.grpc.ManagedChannel;
import io.grpc.Server;
import io.grpc.Status;
import io.grpc.inprocess.InProcessChannelBuilder;
import io.grpc.inprocess.InProcessServerBuilder;
import io.grpc.stub.StreamObserver;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import ru.practicum.ewm.stats.proto.ActionTypeProto;
import ru.practicum.ewm.stats.proto.InteractionsCountRequestProto;
import ru.practicum.ewm.stats.proto.RecommendationsControllerGrpc;
import ru.practicum.ewm.stats.proto.RecommendedEventProto;
import ru.practicum.ewm.stats.proto.SimilarEventsRequestProto;
import ru.practicum.ewm.stats.proto.UserActionControllerGrpc;
import ru.practicum.ewm.stats.proto.UserActionProto;
import ru.practicum.ewm.stats.proto.UserPredictionsRequestProto;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Клиенты проверяются на настоящем gRPC-сервере в памяти процесса, без сети.
 */
class GrpcStatsClientsTest {
    private final AtomicReference<UserActionProto> receivedAction = new AtomicReference<>();
    private final AtomicReference<SimilarEventsRequestProto> receivedSimilarRequest = new AtomicReference<>();
    private final AtomicReference<Status> collectorFailure = new AtomicReference<>();

    private Server server;
    private ManagedChannel channel;
    private CollectorClient collectorClient;
    private AnalyzerClient analyzerClient;

    @BeforeEach
    void setUp() throws IOException {
        String name = UUID.randomUUID().toString();
        server = InProcessServerBuilder.forName(name)
                .directExecutor()
                .addService(new FakeCollector())
                .addService(new FakeAnalyzer())
                .build()
                .start();
        channel = InProcessChannelBuilder.forName(name).directExecutor().build();

        collectorClient = new CollectorClient();
        ReflectionTestUtils.setField(collectorClient, "client", UserActionControllerGrpc.newBlockingStub(channel));
        analyzerClient = new AnalyzerClient();
        ReflectionTestUtils.setField(analyzerClient, "client", RecommendationsControllerGrpc.newBlockingStub(channel));
    }

    @AfterEach
    void tearDown() {
        channel.shutdownNow();
        server.shutdownNow();
    }

    @Test
    void collector_sendView_sendsViewAction() {
        collectorClient.sendView(1, 2);

        UserActionProto action = receivedAction.get();
        assertThat(action.getUserId()).isEqualTo(1);
        assertThat(action.getEventId()).isEqualTo(2);
        assertThat(action.getActionType()).isEqualTo(ActionTypeProto.ACTION_VIEW);
        assertThat(action.hasTimestamp()).isTrue();
    }

    @Test
    void collector_sendRegisterAndLike_sendCorrespondingActions() {
        collectorClient.sendRegister(1, 2);
        assertThat(receivedAction.get().getActionType()).isEqualTo(ActionTypeProto.ACTION_REGISTER);

        collectorClient.sendLike(1, 2);
        assertThat(receivedAction.get().getActionType()).isEqualTo(ActionTypeProto.ACTION_LIKE);
    }

    @Test
    void collector_serviceFailure_throwsStatsClientException() {
        collectorFailure.set(Status.UNAVAILABLE);

        assertThatThrownBy(() -> collectorClient.sendLike(1, 2))
                .isInstanceOf(StatsClientException.class);
    }

    @Test
    void analyzer_getSimilarEvents_passesRequestAndReturnsAllEvents() {
        List<RecommendedEventProto> events = analyzerClient.getSimilarEvents(5, 7, 3).toList();

        SimilarEventsRequestProto request = receivedSimilarRequest.get();
        assertThat(request.getEventId()).isEqualTo(5);
        assertThat(request.getUserId()).isEqualTo(7);
        assertThat(request.getMaxResults()).isEqualTo(3);
        assertThat(events).extracting(RecommendedEventProto::getEventId).containsExactly(100L, 101L);
    }

    @Test
    void analyzer_getRecommendationsForUser_returnsStream() {
        List<RecommendedEventProto> events = analyzerClient.getRecommendationsForUser(7, 10).toList();

        assertThat(events).hasSize(1);
        assertThat(events.get(0).getScore()).isEqualTo(0.67);
    }

    @Test
    void analyzer_getRatings_returnsMapByEventId() {
        Map<Long, Double> ratings = analyzerClient.getRatings(List.of(1L, 2L));

        assertThat(ratings).containsEntry(1L, 1.5).containsEntry(2L, 3.0);
    }

    @Test
    void analyzer_getRatings_emptyIds_doesNotCallService() {
        assertThat(analyzerClient.getRatings(List.of())).isEmpty();
    }

    private class FakeCollector extends UserActionControllerGrpc.UserActionControllerImplBase {
        @Override
        public void collectUserAction(UserActionProto request, StreamObserver<Empty> responseObserver) {
            if (collectorFailure.get() != null) {
                responseObserver.onError(collectorFailure.get().asRuntimeException());
                return;
            }
            receivedAction.set(request);
            responseObserver.onNext(Empty.getDefaultInstance());
            responseObserver.onCompleted();
        }
    }

    private class FakeAnalyzer extends RecommendationsControllerGrpc.RecommendationsControllerImplBase {
        @Override
        public void getRecommendationsForUser(UserPredictionsRequestProto request,
                                              StreamObserver<RecommendedEventProto> responseObserver) {
            responseObserver.onNext(event(100, 0.67));
            responseObserver.onCompleted();
        }

        @Override
        public void getSimilarEvents(SimilarEventsRequestProto request,
                                     StreamObserver<RecommendedEventProto> responseObserver) {
            receivedSimilarRequest.set(request);
            responseObserver.onNext(event(100, 0.9));
            responseObserver.onNext(event(101, 0.5));
            responseObserver.onCompleted();
        }

        @Override
        public void getInteractionsCount(InteractionsCountRequestProto request,
                                         StreamObserver<RecommendedEventProto> responseObserver) {
            for (long eventId : request.getEventIdList()) {
                responseObserver.onNext(event(eventId, eventId * 1.5));
            }
            responseObserver.onCompleted();
        }

        private RecommendedEventProto event(long eventId, double score) {
            return RecommendedEventProto.newBuilder().setEventId(eventId).setScore(score).build();
        }
    }
}
