package ru.practicum.stats.client.grpc;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;

/**
 * gRPC-клиенты Collector и Analyzer. Каналы создаёт grpc-client-spring-boot-starter
 * по настройкам grpc.client.collector и grpc.client.analyzer; соединение устанавливается при первом вызове.
 */
@AutoConfiguration
public class GrpcStatsClientAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    public CollectorClient collectorClient() {
        return new CollectorClient();
    }

    @Bean
    @ConditionalOnMissingBean
    public AnalyzerClient analyzerClient() {
        return new AnalyzerClient();
    }
}
