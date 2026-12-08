package ru.practicum.ewm.stats.analyzer.config;

import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.LongDeserializer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import ru.practicum.ewm.stats.analyzer.kafka.KafkaListenerLoop;
import ru.practicum.ewm.stats.analyzer.service.StatsStorageService;
import ru.practicum.ewm.stats.avro.EventSimilarityAvro;
import ru.practicum.ewm.stats.avro.UserActionAvro;
import ru.practicum.ewm.stats.serialization.EventSimilarityDeserializer;
import ru.practicum.ewm.stats.serialization.UserActionDeserializer;

import java.util.Properties;

/**
 * Два независимых потребителя: действия пользователей и сходство мероприятий.
 * Они работают в разных потоках с разными группами, чтобы один топик не задерживал другой.
 */
@Configuration
public class KafkaListenersConfig {

    @Bean
    public KafkaListenerLoop<UserActionAvro> userActionsListener(AnalyzerKafkaProperties kafkaProperties,
                                                                 StatsStorageService storageService) {
        KafkaConsumer<Long, UserActionAvro> consumer = new KafkaConsumer<>(consumerProperties(
                kafkaProperties, kafkaProperties.userActionsGroupId(), UserActionDeserializer.class));
        return new KafkaListenerLoop<>("user-actions", kafkaProperties.userActionsTopic(), consumer,
                kafkaProperties.pollTimeout(), storageService::saveUserAction);
    }

    @Bean
    public KafkaListenerLoop<EventSimilarityAvro> similarityListener(AnalyzerKafkaProperties kafkaProperties,
                                                                     StatsStorageService storageService) {
        KafkaConsumer<Long, EventSimilarityAvro> consumer = new KafkaConsumer<>(consumerProperties(
                kafkaProperties, kafkaProperties.similarityGroupId(), EventSimilarityDeserializer.class));
        return new KafkaListenerLoop<>("similarity", kafkaProperties.similarityTopic(), consumer,
                kafkaProperties.pollTimeout(), storageService::saveSimilarity);
    }

    private static Properties consumerProperties(AnalyzerKafkaProperties kafkaProperties,
                                                 String groupId,
                                                 Class<?> valueDeserializer) {
        Properties properties = new Properties();
        properties.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, kafkaProperties.bootstrapServers());
        properties.put(ConsumerConfig.GROUP_ID_CONFIG, groupId);
        properties.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, LongDeserializer.class);
        properties.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, valueDeserializer);
        properties.put(ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, false);
        properties.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        return properties;
    }
}
