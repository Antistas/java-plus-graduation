package ru.practicum.ewm.stats.collector.mapper;

import com.google.protobuf.Timestamp;
import org.junit.jupiter.api.Test;
import ru.practicum.ewm.stats.avro.ActionTypeAvro;
import ru.practicum.ewm.stats.avro.UserActionAvro;
import ru.practicum.ewm.stats.proto.ActionTypeProto;
import ru.practicum.ewm.stats.proto.UserActionProto;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class UserActionMapperTest {

    @Test
    void toAvro_convertsAllFields() {
        UserActionProto proto = UserActionProto.newBuilder()
                .setUserId(1)
                .setEventId(2)
                .setActionType(ActionTypeProto.ACTION_REGISTER)
                .setTimestamp(Timestamp.newBuilder().setSeconds(1_700_000_000L).setNanos(500_000_000).build())
                .build();

        UserActionAvro avro = UserActionMapper.toAvro(proto);

        assertEquals(1L, avro.getUserId());
        assertEquals(2L, avro.getEventId());
        assertEquals(ActionTypeAvro.REGISTER, avro.getActionType());
        assertEquals(Instant.ofEpochMilli(1_700_000_000_500L), avro.getTimestamp());
    }

    @Test
    void toAvro_mapsEveryActionType() {
        assertEquals(ActionTypeAvro.VIEW, UserActionMapper.toAvro(withType(ActionTypeProto.ACTION_VIEW)).getActionType());
        assertEquals(ActionTypeAvro.LIKE, UserActionMapper.toAvro(withType(ActionTypeProto.ACTION_LIKE)).getActionType());
    }

    @Test
    void toAvro_withoutTimestamp_usesCurrentTime() {
        UserActionAvro avro = UserActionMapper.toAvro(withType(ActionTypeProto.ACTION_VIEW));

        assertNotNull(avro.getTimestamp());
    }

    @Test
    void toAvro_unrecognizedType_throws() {
        UserActionProto proto = UserActionProto.newBuilder().setActionTypeValue(99).build();

        assertThrows(IllegalArgumentException.class, () -> UserActionMapper.toAvro(proto));
    }

    private static UserActionProto withType(ActionTypeProto type) {
        return UserActionProto.newBuilder().setUserId(1).setEventId(2).setActionType(type).build();
    }
}
