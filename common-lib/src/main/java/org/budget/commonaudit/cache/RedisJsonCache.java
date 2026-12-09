package org.budget.commonaudit.cache;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * Кэш в Redis со значениями в JSON: ключ {name}:{id}, у каждой записи TTL.
 * Ошибка Redis не ломает бизнес-операцию: кэш пропускается, данные берутся из источника.
 * Попадания, промахи и сбросы пишутся в лог.
 * {@link #inMemory} — то же самое без Redis, для тестов.
 */
public class RedisJsonCache {
    private static final Logger log = LoggerFactory.getLogger(RedisJsonCache.class);

    private final StringRedisTemplate redis;
    private final ObjectMapper json;
    private final String name;
    private final Duration ttl;

    public RedisJsonCache(StringRedisTemplate redis, ObjectMapper json, String name, Duration ttl) {
        this.redis = redis;
        this.json = json;
        this.name = name;
        this.ttl = ttl;
    }

    /** Кэш в памяти процесса (без TTL) — для тестов без Redis. */
    public static RedisJsonCache inMemory(ObjectMapper json, String name) {
        Map<String, String> store = new ConcurrentHashMap<>();
        return new RedisJsonCache(null, json, name, Duration.ZERO) {
            @Override
            protected String readRaw(String key) {
                return store.get(key);
            }

            @Override
            protected void writeRaw(String key, String value) {
                store.put(key, value);
            }

            @Override
            protected boolean deleteRaw(String key) {
                return store.remove(key) != null;
            }
        };
    }

    public String name() {
        return name;
    }

    public <T> Optional<T> get(String id, Class<T> type) {
        return read(id).map(value -> json.readValue(value, type));
    }

    public <T> Optional<T> get(String id, TypeReference<T> type) {
        return read(id).map(value -> json.readValue(value, type));
    }

    /** Значение из кэша, а при промахе — из loader с сохранением в кэш. */
    public <T> T getOrLoad(String id, TypeReference<T> type, Supplier<T> loader) {
        Optional<T> cached = get(id, type);
        if (cached.isPresent()) {
            return cached.get();
        }
        T value = loader.get();
        if (value != null) {
            put(id, value);
        }
        return value;
    }

    public void put(String id, Object value) {
        try {
            writeRaw(key(id), json.writeValueAsString(value));
        } catch (RuntimeException e) {
            log.warn("Кэш {}: не удалось сохранить {}: {}", name, id, e.getMessage());
        }
    }

    public void evict(String id) {
        try {
            if (deleteRaw(key(id))) {
                log.info("Кэш {}: сброшен {}", name, id);
            }
        } catch (RuntimeException e) {
            log.warn("Кэш {}: не удалось сбросить {}: {}", name, id, e.getMessage());
        }
    }

    private Optional<String> read(String id) {
        try {
            String value = readRaw(key(id));
            log.debug("Кэш {}: {} {}", name, value == null ? "промах" : "попадание", id);
            return Optional.ofNullable(value);
        } catch (RuntimeException e) {
            log.warn("Кэш {} недоступен, читаю из источника: {}", name, e.getMessage());
            return Optional.empty();
        }
    }

    protected String readRaw(String key) {
        return redis.opsForValue().get(key);
    }

    protected void writeRaw(String key, String value) {
        redis.opsForValue().set(key, value, ttl);
    }

    protected boolean deleteRaw(String key) {
        return Boolean.TRUE.equals(redis.delete(key));
    }

    private String key(String id) {
        return name + ":" + id;
    }
}
