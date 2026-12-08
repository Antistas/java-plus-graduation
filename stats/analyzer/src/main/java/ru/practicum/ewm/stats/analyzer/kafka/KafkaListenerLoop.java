package ru.practicum.ewm.stats.analyzer.kafka;

import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.ConsumerRecords;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.errors.WakeupException;
import org.springframework.context.SmartLifecycle;

import java.time.Duration;
import java.util.List;
import java.util.function.Consumer;

/**
 * Цикл чтения одного топика Kafka в отдельном потоке. Каждое сообщение передаётся обработчику,
 * смещения фиксируются после обработки пачки сообщений.
 *
 * <p>Ошибка обработки одного сообщения логируется, и чтение продолжается, чтобы
 * одно некорректное сообщение не останавливало весь топик.
 */
@Slf4j
public class KafkaListenerLoop<V> implements SmartLifecycle {
    private static final long STOP_TIMEOUT_MS = 10_000;

    private final String name;
    private final String topic;
    private final KafkaConsumer<Long, V> consumer;
    private final Duration pollTimeout;
    private final Consumer<V> handler;

    private volatile boolean running;
    private Thread worker;

    public KafkaListenerLoop(String name,
                             String topic,
                             KafkaConsumer<Long, V> consumer,
                             Duration pollTimeout,
                             Consumer<V> handler) {
        this.name = name;
        this.topic = topic;
        this.consumer = consumer;
        this.pollTimeout = pollTimeout;
        this.handler = handler;
    }

    @Override
    public void start() {
        running = true;
        worker = new Thread(this::run, "kafka-loop-" + name);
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
            consumer.subscribe(List.of(topic));
            log.info("Listening to topic {}", topic);
            while (running) {
                ConsumerRecords<Long, V> records = consumer.poll(pollTimeout);
                for (ConsumerRecord<Long, V> record : records) {
                    handle(record);
                }
                if (!records.isEmpty()) {
                    consumer.commitSync();
                }
            }
        } catch (WakeupException exception) {
            // Штатная остановка
            log.info("Stopped listening to topic {}", topic);
        } catch (RuntimeException exception) {
            log.error("Listening to topic {} stopped because of an error", topic, exception);
        } finally {
            running = false;
            // Закрывает тот же поток, который читал топик
            consumer.close();
        }
    }

    private void handle(ConsumerRecord<Long, V> record) {
        try {
            handler.accept(record.value());
        } catch (RuntimeException exception) {
            log.error("Failed to handle message from topic {}, offset {}", topic, record.offset(), exception);
        }
    }
}
