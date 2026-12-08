package ru.practicum.ewm.stats.analyzer.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * Настройки Kafka из config-server.
 */
@ConfigurationProperties(prefix = "analyzer.kafka")
public record AnalyzerKafkaProperties(String bootstrapServers,
                                      String userActionsTopic,
                                      String similarityTopic,
                                      String userActionsGroupId,
                                      String similarityGroupId,
                                      Duration pollTimeout) {
}
