package org.budget.authservice.client;

import java.util.UUID;

/** Что authservice нужно знать о группах пользователя (данные в groupservice). */
public interface GroupMembershipClient {

    /** Лидер ли пользователь хотя бы одной группы. Удалять такой аккаунт нельзя (API.md). */
    boolean isLeaderAnywhere(UUID userId);
}
