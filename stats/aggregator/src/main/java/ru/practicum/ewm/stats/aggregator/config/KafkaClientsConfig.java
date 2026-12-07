package ru.practicum.ewm.stats.aggregator.config;

import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.serialization.LongDeserializer;
import org.apache.kafka.common.serialization.LongSerializer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import ru.practicum.ewm.stats.avro.EventSimilarityAvro;
import ru.practicum.ewm.stats.avro.UserActionAvro;
import ru.practicum.ewm.stats.serialization.AvroSerializer;
import ru.practicum.ewm.stats.serialization.UserActionDeserializer;

import java.util.Properties;

/**
 * Консьюмер и продюсер закрываются Spring при остановке приложения,
 * уже после того, как остановился цикл обработки.
 */
@Configuration
public class KafkaClientsConfig {

    /**
     * Консьюмер действий пользователей.
     *
     * <p>Состояние расчёта хранится только в памяти, поэтому смещения не фиксируются:
     * после перезапуска сервис читает топик с начала и восстанавливает веса и суммы.
     * Повторно отправленные значения сходства Analyzer просто перезаписывает.
     */
    @Bean
    public KafkaConsumer<Long, UserActionAvro> userActionConsumer(AggregatorKafkaProperties kafkaProperties) {
        Properties properties = new Properties();
        properties.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, kafkaProperties.bootstrapServers());
        properties.put(ConsumerConfig.GROUP_ID_CONFIG, kafkaProperties.groupId());
        properties.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, LongDeserializer.class);
        properties.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, UserActionDeserializer.class);
        properties.put(ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, false);
        properties.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        return new KafkaConsumer<>(properties);
    }

    @Bean
    public KafkaProducer<Long, EventSimilarityAvro> similarityProducer(AggregatorKafkaProperties kafkaProperties) {
        Properties properties = new Properties();
        properties.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, kafkaProperties.bootstrapServers());
        properties.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, LongSerializer.class);
        properties.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, AvroSerializer.class);
        properties.put(ProducerConfig.ACKS_CONFIG, "all");
        return new KafkaProducer<>(properties);
    }
}
