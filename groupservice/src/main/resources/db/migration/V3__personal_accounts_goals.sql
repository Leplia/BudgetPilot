-- Тип группы: PERSONAL — личный счёт пользователя (создаётся автоматически, только владелец),
-- SHARED — общая группа с участниками
ALTER TABLE family_groups
    ADD COLUMN type           VARCHAR(16)    NOT NULL DEFAULT 'SHARED',
    ADD COLUMN has_income     BOOLEAN        NOT NULL DEFAULT TRUE,
    ADD COLUMN monthly_budget DECIMAL(14, 2),
    ADD COLUMN archived       BOOLEAN        NOT NULL DEFAULT FALSE;

ALTER TABLE family_groups
    ADD CONSTRAINT chk_family_groups_type CHECK (type IN ('PERSONAL', 'SHARED')),
    ADD CONSTRAINT chk_family_groups_monthly_budget CHECK (monthly_budget IS NULL OR monthly_budget >= 0);

-- У пользователя ровно один личный счёт
CREATE UNIQUE INDEX ux_family_groups_personal_owner ON family_groups (owner_id) WHERE type = 'PERSONAL';

-- Цели накоплений группы: на что копим, сколько нужно и сколько уже отложено
CREATE TABLE group_goals (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    group_id      UUID           NOT NULL,
    title         VARCHAR(100)   NOT NULL,
    icon          VARCHAR(32),
    target_amount DECIMAL(14, 2) NOT NULL CHECK (target_amount > 0),
    saved_amount  DECIMAL(14, 2) NOT NULL DEFAULT 0 CHECK (saved_amount >= 0),
    deadline      DATE,
    created_at    TIMESTAMP      NOT NULL DEFAULT now(),
    updated_at    TIMESTAMP,
    created_by    UUID,
    CONSTRAINT fk_group_goals_group FOREIGN KEY (group_id) REFERENCES family_groups (id) ON DELETE CASCADE
);

CREATE INDEX idx_group_goals_group_id ON group_goals (group_id);
