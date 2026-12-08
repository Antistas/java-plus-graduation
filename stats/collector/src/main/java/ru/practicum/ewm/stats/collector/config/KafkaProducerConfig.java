package ru.practicum.ewm.stats.collector.config;

import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.serialization.LongSerializer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import ru.practicum.ewm.stats.avro.UserActionAvro;
import ru.practicum.ewm.stats.serialization.AvroSerializer;

import java.util.Properties;

@Configuration
public class KafkaProducerConfig {

    /**
     * Продюсер действий пользователей. Ключ сообщения — идентификатор мероприятия,
     * поэтому действия с одним мероприятием попадают в одну партицию в порядке отправки.
     * Spring закрывает продюсер при остановке приложения.
     */
    @Bean
    public KafkaProducer<Long, UserActionAvro> userActionProducer(CollectorKafkaProperties kafkaProperties) {
        Properties properties = new Properties();
        properties.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, kafkaProperties.bootstrapServers());
        properties.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, LongSerializer.class);
        properties.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, AvroSerializer.class);
        properties.put(ProducerConfig.ACKS_CONFIG, "all");
        return new KafkaProducer<>(properties);
    }
}
