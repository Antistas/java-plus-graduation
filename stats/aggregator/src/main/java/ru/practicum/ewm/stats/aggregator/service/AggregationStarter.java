package ru.practicum.ewm.stats.aggregator.service;

import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.ConsumerRecords;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.errors.WakeupException;
import org.springframework.context.SmartLifecycle;
import org.springframework.stereotype.Component;
import ru.practicum.ewm.stats.aggregator.config.AggregatorKafkaProperties;
import ru.practicum.ewm.stats.avro.EventSimilarityAvro;
import ru.practicum.ewm.stats.avro.UserActionAvro;

import java.util.List;

/**
 * Читает действия пользователей из Kafka, пересчитывает сходство мероприятий
 * и отправляет результат в топик сходства. Цикл работает в отдельном потоке.
 */
@Slf4j
@Component
public class AggregationStarter implements SmartLifecycle {
    private static final long STOP_TIMEOUT_MS = 10_000;

    private final KafkaConsumer<Long, UserActionAvro> consumer;
    private final KafkaProducer<Long, EventSimilarityAvro> producer;
    private final AggregatorKafkaProperties kafkaProperties;
    private final SimilarityCalculator calculator = new SimilarityCalculator();

    private volatile boolean running;
    private Thread worker;

    public AggregationStarter(KafkaConsumer<Long, UserActionAvro> consumer,
                              KafkaProducer<Long, EventSimilarityAvro> producer,
                              AggregatorKafkaProperties kafkaProperties) {
        this.consumer = consumer;
        this.producer = producer;
        this.kafkaProperties = kafkaProperties;
    }

    @Override
    public void start() {
        running = true;
        worker = new Thread(this::run, "aggregation-loop");
        worker.start();
    }

    @Override
    public void stop() {
        running = false;
        // Прерывает ожидание в poll(), чтобы цикл завершился сразу
        consumer.wakeup();
        try {
            worker.join(STOP_TIMEOUT_MS);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
        }
    }

    @Override
    public boolean isRunning() {
        return running;
    }

    private void run() {
        try {
            consumer.subscribe(List.of(kafkaProperties.userActionsTopic()));
            log.info("Aggregation started, topic {}", kafkaProperties.userActionsTopic());
            while (running) {
                ConsumerRecords<Long, UserActionAvro> records = consumer.poll(kafkaProperties.pollTimeout());
                for (ConsumerRecord<Long, UserActionAvro> record : records) {
                    handle(record.value());
                }
            }
        } catch (WakeupException exception) {
            // Штатная остановка
            log.info("Aggregation stopped");
        } catch (RuntimeException exception) {
            log.error("Aggregation stopped because of an error", exception);
        } finally {
            producer.flush();
            running = false;
        }
    }

    private void handle(UserActionAvro action) {
        log.debug("User action: {}", action);
        for (EventSimilarityAvro similarity : calculator.update(action)) {
            producer.send(
                    new ProducerRecord<>(kafkaProperties.similarityTopic(), similarity.getEventA(), similarity),
                    (metadata, exception) -> {
                        if (exception != null) {
                            log.error("Failed to send similarity {}", similarity, exception);
                        }
                    });
        }
    }
}
