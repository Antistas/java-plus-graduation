package ru.practicum.ewm.stats.collector.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Настройки Kafka из config-server.
 */
@ConfigurationProperties(prefix = "collector.kafka")
public record CollectorKafkaProperties(String bootstrapServers, String userActionsTopic) {
}
