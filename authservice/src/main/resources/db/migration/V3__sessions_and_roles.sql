-- ЛР5: refresh-токен больше не хранится в учётной записи — сессии живут в Redis с TTL
ALTER TABLE credentials DROP COLUMN refresh_token;

-- Роль в системе: USER или ADMIN (роли внутри групп хранит groupservice)
ALTER TABLE credentials
    ADD COLUMN role VARCHAR(16) NOT NULL DEFAULT 'USER';
ALTER TABLE credentials
    ADD CONSTRAINT chk_credentials_role CHECK (role IN ('USER', 'ADMIN'));
