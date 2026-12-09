package org.budget.transactionservice.integration;

import org.budget.commonaudit.cache.RedisJsonCache;
import org.budget.commonaudit.events.BudgetEvents;
import org.budget.transactionservice.events.GroupEventsHandler;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Обработка событий groupservice из Kafka: каскадное удаление, отмена запросов, сброс кэша ролей. */
class GroupEventsIntegrationTest extends AbstractTxIntegrationTest {

    @Autowired
    private GroupEventsHandler handler;
    @Autowired
    private RedisJsonCache roleCache;
    @Autowired
    private RedisJsonCache groupCache;

    @Test
    @DisplayName("group.deleted: операции и запросы группы удалены, другие группы не тронуты")
    void groupDeleted_removesGroupData() throws Exception {
        UUID otherGroup = UUID.randomUUID();
        createTx(groupId, parent, "income", "1000", "salary", "Зарплата", null);
        createTx(otherGroup, parent, "income", "500", "salary", "Чужая группа", null);
        UUID approved = createRequest("Наушники", "2000");
        mockMvc.perform(post("/api/v1/requests/{id}/approve", approved).header(USER_HEADER, parent))
                .andExpect(status().isOk());
        createRequest("Книга", "700");

        handler.onGroupDeleted(new BudgetEvents.GroupDeleted(groupId));

        mockMvc.perform(get("/api/v1/groups/{g}/transactions", groupId).header(USER_HEADER, parent))
                .andExpect(jsonPath("$.total").value(0));
        mockMvc.perform(get("/api/v1/groups/{g}/requests", groupId).header(USER_HEADER, parent))
                .andExpect(jsonPath("$.length()").value(0));
        mockMvc.perform(get("/api/v1/groups/{g}/transactions", otherGroup).header(USER_HEADER, parent))
                .andExpect(jsonPath("$.total").value(1));
    }

    @Test
    @DisplayName("group.member.removed: pending-запросы ушедшего удалены, рассмотренные остаются")
    void memberRemoved_cancelsPendingRequests() throws Exception {
        UUID approved = createRequest("Наушники", "2000");
        mockMvc.perform(post("/api/v1/requests/{id}/approve", approved).header(USER_HEADER, parent))
                .andExpect(status().isOk());
        createRequest("Книга", "700");
        createRequest("Мяч", "900");

        handler.onMemberRemoved(new BudgetEvents.GroupMemberRemoved(groupId, child));

        mockMvc.perform(get("/api/v1/groups/{g}/requests", groupId).header(USER_HEADER, parent))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(approved.toString()))
                .andExpect(jsonPath("$[0].status").value("approved"));
        // повторная доставка события ничего не ломает
        handler.onMemberRemoved(new BudgetEvents.GroupMemberRemoved(groupId, child));
    }

    @Test
    @DisplayName("group.member.role_changed и group.deleted сбрасывают закешированные роли и валюту")
    void events_evictCache() {
        String group = groupId.toString();
        roleCache.put(group, Map.of(child.toString(), "CHILD", parent.toString(), "PARENT"));
        groupCache.put(group, "BYN");

        handler.onRoleChanged(new BudgetEvents.GroupMemberRoleChanged(groupId, child, "PARENT"));
        assertThat(roleCache.get(group, Map.class)).get().isEqualTo(Map.of(parent.toString(), "PARENT"));

        handler.onGroupDeleted(new BudgetEvents.GroupDeleted(groupId));
        assertThat(roleCache.get(group, Map.class)).isEmpty();
        assertThat(groupCache.get(group, String.class)).isEmpty();
    }
}
