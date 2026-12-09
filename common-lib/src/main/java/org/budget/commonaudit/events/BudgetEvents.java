package org.budget.commonaudit.events;

import java.util.List;
import java.util.UUID;

/**
 * События между сервисами. Каждое публикуется в свой топик Kafka (имя топика = имя события),
 * ключ сообщения — id группы или пользователя, поэтому события одного объекта обрабатываются по порядку.
 */
public final class BudgetEvents {
    private BudgetEvents() {
    }

    public static final String GROUP_DELETED = "group.deleted";
    public static final String GROUP_MEMBER_REMOVED = "group.member.removed";
    public static final String GROUP_MEMBER_ROLE_CHANGED = "group.member.role_changed";
    public static final String USER_DELETED = "user.deleted";
    public static final String USER_UPDATED = "user.updated";
    public static final String USER_REGISTERED = "user.registered";
    public static final String GROUP_UPDATED = "group.updated";

    /** Все топики; для каждого создаётся ещё топик ошибок с суффиксом .DLT. */
    public static final List<String> TOPICS = List.of(GROUP_DELETED, GROUP_MEMBER_REMOVED, GROUP_MEMBER_ROLE_CHANGED,
            USER_DELETED, USER_UPDATED, USER_REGISTERED, GROUP_UPDATED);

    /** groupservice → transactionservice: удалить операции и запросы группы, сбросить кеш ролей. */
    public record GroupDeleted(UUID groupId) implements Event {
        @Override
        public String topic() {
            return GROUP_DELETED;
        }

        @Override
        public String key() {
            return groupId.toString();
        }
    }

    /** groupservice → transactionservice: отменить pending-запросы ушедшего участника, сбросить кеш роли. */
    public record GroupMemberRemoved(UUID groupId, UUID userId) implements Event {
        @Override
        public String topic() {
            return GROUP_MEMBER_REMOVED;
        }

        @Override
        public String key() {
            return groupId.toString();
        }
    }

    /** groupservice → transactionservice: роль изменилась, кешированную роль нужно сбросить. */
    public record GroupMemberRoleChanged(UUID groupId, UUID userId, String role) implements Event {
        @Override
        public String topic() {
            return GROUP_MEMBER_ROLE_CHANGED;
        }

        @Override
        public String key() {
            return groupId.toString();
        }
    }

    /** authservice → groupservice: убрать пользователя из всех групп. */
    public record UserDeleted(UUID userId) implements Event {
        @Override
        public String topic() {
            return USER_DELETED;
        }

        @Override
        public String key() {
            return userId.toString();
        }
    }

    /** authservice → groupservice: имя или аватар изменились, кешированную карточку нужно сбросить. */
    public record UserUpdated(UUID userId) implements Event {
        @Override
        public String topic() {
            return USER_UPDATED;
        }

        @Override
        public String key() {
            return userId.toString();
        }
    }

    /** authservice → groupservice: новый пользователь, нужно завести ему личный счёт в его базовой валюте. */
    public record UserRegistered(UUID userId, String baseCurrency) implements Event {
        @Override
        public String topic() {
            return USER_REGISTERED;
        }

        @Override
        public String key() {
            return userId.toString();
        }
    }

    /** groupservice → transactionservice: изменились настройки группы (валюта, доходы, архив), кеш нужно сбросить. */
    public record GroupUpdated(UUID groupId) implements Event {
        @Override
        public String topic() {
            return GROUP_UPDATED;
        }

        @Override
        public String key() {
            return groupId.toString();
        }
    }

    /** Общий тип событий. */
    public interface Event {
        String topic();

        String key();
    }
}
