package org.budget.commonaudit.kafka;

import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.header.Header;
import org.budget.commonaudit.grpc.RequestIds;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.kafka.listener.RecordInterceptor;

import java.nio.charset.StandardCharsets;

/** Consumer: requestId из заголовка сообщения в MDC и лог получения и результата обработки. */
public class LoggingRecordInterceptor implements RecordInterceptor<Object, Object> {
    private static final Logger log = LoggerFactory.getLogger(LoggingRecordInterceptor.class);

    @Override
    public ConsumerRecord<Object, Object> intercept(ConsumerRecord<Object, Object> record,
                                                    Consumer<Object, Object> consumer) {
        Header header = record.headers().lastHeader(RequestIds.HEADER_NAME);
        MDC.put(RequestIds.MDC_KEY, header == null ? RequestIds.newId()
                : new String(header.value(), StandardCharsets.UTF_8));
        log.info("Kafka <- {} key={} offset={}: {}", record.topic(), record.key(), record.offset(), record.value());
        return record;
    }

    @Override
    public void success(ConsumerRecord<Object, Object> record, Consumer<Object, Object> consumer) {
        log.info("Kafka <- {} offset={} обработано", record.topic(), record.offset());
    }

    @Override
    public void failure(ConsumerRecord<Object, Object> record, Exception exception,
                        Consumer<Object, Object> consumer) {
        log.warn("Kafka <- {} offset={} ошибка обработки: {}", record.topic(), record.offset(), exception.getMessage());
    }

    @Override
    public void afterRecord(ConsumerRecord<Object, Object> record, Consumer<Object, Object> consumer) {
        MDC.remove(RequestIds.MDC_KEY);
    }
}
