package ru.practicum.ewm.stats.serialization;

import ru.practicum.ewm.stats.avro.EventSimilarityAvro;

/**
 * Десериализатор сообщений топика stats.events-similarity.v1.
 */
public class EventSimilarityDeserializer extends BaseAvroDeserializer<EventSimilarityAvro> {

    public EventSimilarityDeserializer() {
        super(EventSimilarityAvro.getClassSchema());
    }
}
