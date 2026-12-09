package org.budget.commonaudit.kafka;

import org.budget.commonaudit.events.BudgetEvents;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.context.annotation.Bean;
import org.apache.kafka.common.TopicPartition;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaAdmin;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.CommonErrorHandler;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.listener.RecordInterceptor;
import org.springframework.util.backoff.FixedBackOff;

import java.util.ArrayList;
import java.util.List;

/**
 * Общая настройка Kafka для сервисов:
 * - топики событий и топики ошибок .DLT;
 * - producer событий после коммита ({@link KafkaEventRelay});
 * - обработка ошибок consumer: 2 повтора с паузой 1 с, затем сообщение уходит в топик .DLT
 *   и не блокирует следующие сообщения;
 * - логирование получения и обработки сообщений.
 */
@AutoConfiguration(afterName = "org.springframework.boot.kafka.autoconfigure.KafkaAutoConfiguration")
@ConditionalOnClass(KafkaTemplate.class)
@ConditionalOnBean(KafkaTemplate.class)
public class KafkaEventsAutoConfiguration {
    private static final Logger log = LoggerFactory.getLogger(KafkaEventsAutoConfiguration.class);
    public static final String DLT_SUFFIX = ".DLT";

    @Bean
    public KafkaEventRelay kafkaEventRelay(KafkaTemplate<Object, Object> kafkaTemplate) {
        return new KafkaEventRelay(kafkaTemplate);
    }

    @Bean
    public KafkaAdmin.NewTopics budgetTopics() {
        List<org.apache.kafka.clients.admin.NewTopic> topics = new ArrayList<>();
        for (String topic : BudgetEvents.TOPICS) {
            topics.add(TopicBuilder.name(topic).partitions(1).replicas(1).build());
            topics.add(TopicBuilder.name(topic + DLT_SUFFIX).partitions(1).replicas(1).build());
        }
        return new KafkaAdmin.NewTopics(topics.toArray(org.apache.kafka.clients.admin.NewTopic[]::new));
    }

    @Bean
    public CommonErrorHandler kafkaErrorHandler(KafkaTemplate<Object, Object> kafkaTemplate) {
        // Имя топика ошибок задаётся явно: <топик>.DLT (у spring-kafka 4 суффикс по умолчанию другой — "-dlt")
        DeadLetterPublishingRecoverer toDlt = new DeadLetterPublishingRecoverer(kafkaTemplate,
                (record, exception) -> new TopicPartition(record.topic() + DLT_SUFFIX, record.partition()));
        DefaultErrorHandler handler = new DefaultErrorHandler((record, exception) -> {
            log.error("Kafka <- {} offset={}: обработка не удалась после повторов, сообщение отправлено в {}.DLT: {}",
                    record.topic(), record.offset(), record.topic(), exception.getMessage());
            toDlt.accept(record, exception);
        }, new FixedBackOff(1000L, 2L));
        handler.setRetryListeners((record, ex, attempt) ->
                log.warn("Kafka <- {} offset={}: попытка {} не удалась: {}", record.topic(), record.offset(), attempt,
                        ex.getMessage()));
        return handler;
    }

    @Bean
    public RecordInterceptor<Object, Object> loggingRecordInterceptor() {
        return new LoggingRecordInterceptor();
    }
}
