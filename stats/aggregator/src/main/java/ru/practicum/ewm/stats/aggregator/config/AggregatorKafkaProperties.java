package ru.practicum.ewm.stats.aggregator.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * Настройки Kafka из config-server.
 */
@ConfigurationProperties(prefix = "aggregator.kafka")
public record AggregatorKafkaProperties(String bootstrapServers,
                                        String groupId,
                                        String userActionsTopic,
                                        String similarityTopic,
                                        Duration pollTimeout) {
}
