-- Поля группы, нужные API: описание, иконка, валюта, владелец и код приглашения
ALTER TABLE family_groups
    ADD COLUMN description VARCHAR(500),
    ADD COLUMN icon        VARCHAR(32),
    ADD COLUMN currency    VARCHAR(3) NOT NULL DEFAULT 'RUB',
    ADD COLUMN owner_id    UUID,
    ADD COLUMN invite_code VARCHAR(16);

CREATE UNIQUE INDEX ux_family_groups_invite_code ON family_groups (invite_code);

-- Месячный лимит трат участника (используется для детей)
ALTER TABLE group_members
    ADD COLUMN monthly_limit DECIMAL(14, 2);

-- Один пользователь состоит в группе не более одного раза; быстрый поиск групп пользователя
CREATE UNIQUE INDEX ux_group_members_group_user ON group_members (group_id, user_id);
CREATE INDEX idx_group_members_user_id ON group_members (user_id);

-- Месячные лимиты по категориям: categoryId -> сумма
CREATE TABLE group_budgets (
    group_id      UUID           NOT NULL,
    category_id   VARCHAR(32)    NOT NULL,
    monthly_limit DECIMAL(14, 2) NOT NULL,
    PRIMARY KEY (group_id, category_id),
    CONSTRAINT fk_group_budgets_group FOREIGN KEY (group_id) REFERENCES family_groups (id) ON DELETE CASCADE
);
