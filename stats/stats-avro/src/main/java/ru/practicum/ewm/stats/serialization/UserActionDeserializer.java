package ru.practicum.ewm.stats.serialization;

import ru.practicum.ewm.stats.avro.UserActionAvro;

/**
 * Десериализатор сообщений топика stats.user-actions.v1.
 */
public class UserActionDeserializer extends BaseAvroDeserializer<UserActionAvro> {

    public UserActionDeserializer() {
        super(UserActionAvro.getClassSchema());
    }
}
