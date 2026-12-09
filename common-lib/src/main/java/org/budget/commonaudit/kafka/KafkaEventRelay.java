package org.budget.commonaudit.kafka;

import org.apache.kafka.clients.producer.ProducerRecord;
import org.budget.commonaudit.events.BudgetEvents;
import org.budget.commonaudit.grpc.RequestIds;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.nio.charset.StandardCharsets;

/**
 * Producer: отправляет доменное событие в Kafka только после коммита транзакции,
 * чтобы другие сервисы не узнали об изменении, которое откатилось.
 * Ошибка отправки не ломает уже выполненную операцию, а пишется в лог.
 */
public class KafkaEventRelay {
    private static final Logger log = LoggerFactory.getLogger(KafkaEventRelay.class);

    private final KafkaTemplate<Object, Object> kafkaTemplate;

    public KafkaEventRelay(KafkaTemplate<Object, Object> kafkaTemplate) {
        this.kafkaTemplate = kafkaTemplate;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void publish(BudgetEvents.Event event) {
        String requestId = RequestIds.currentOrNew();
        ProducerRecord<Object, Object> record = new ProducerRecord<>(event.topic(), event.key(), event);
        record.headers().add(RequestIds.HEADER_NAME, requestId.getBytes(StandardCharsets.UTF_8));
        try {
            kafkaTemplate.send(record).whenComplete((result, error) -> {
                if (error != null) {
                    log.error("[{}] Kafka -> {}: не удалось отправить {}: {}", requestId, event.topic(), event,
                            error.getMessage());
                } else {
                    log.info("[{}] Kafka -> {} partition={} offset={}: {}", requestId, event.topic(),
                            result.getRecordMetadata().partition(), result.getRecordMetadata().offset(), event);
                }
            });
        } catch (RuntimeException e) {
            log.error("[{}] Kafka -> {}: брокер недоступен, событие {} не отправлено: {}", requestId, event.topic(),
                    event, e.getMessage());
        }
    }
}
