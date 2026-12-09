-- Валюта сводок и цвет аватара пользователя
ALTER TABLE users
    ADD COLUMN base_currency VARCHAR(3),
    ADD COLUMN avatar_color  VARCHAR(16);

-- Заполняем для уже зарегистрированных пользователей (новым значения ставит приложение)
UPDATE users
SET base_currency = CASE upper(country)
        WHEN 'RU' THEN 'RUB' WHEN 'BY' THEN 'BYN' WHEN 'KZ' THEN 'KZT' WHEN 'UZ' THEN 'UZS'
        WHEN 'AM' THEN 'AMD' WHEN 'GE' THEN 'GEL' WHEN 'TR' THEN 'TRY' WHEN 'AE' THEN 'AED'
        WHEN 'TH' THEN 'THB' WHEN 'CN' THEN 'CNY' WHEN 'JP' THEN 'JPY' WHEN 'US' THEN 'USD'
        WHEN 'GB' THEN 'GBP' WHEN 'DE' THEN 'EUR' WHEN 'FR' THEN 'EUR' WHEN 'IT' THEN 'EUR'
        WHEN 'ES' THEN 'EUR' WHEN 'NL' THEN 'EUR' WHEN 'CZ' THEN 'CZK' WHEN 'PL' THEN 'PLN'
        WHEN 'RS' THEN 'RSD' WHEN 'EG' THEN 'EGP' WHEN 'VN' THEN 'VND' WHEN 'IN' THEN 'INR'
        ELSE 'USD' END
WHERE base_currency IS NULL;

UPDATE users SET avatar_color = '#4f46e5' WHERE avatar_color IS NULL;

-- Подтверждён ли email
ALTER TABLE credentials
    ADD COLUMN email_verified BOOLEAN NOT NULL DEFAULT FALSE;

-- Одноразовые токены из писем: подтверждение email и сброс пароля.
-- Хранится только SHA-256 токена, сам токен уходит в письме.
CREATE TABLE account_tokens (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    credential_id UUID         NOT NULL,
    type          VARCHAR(32)  NOT NULL,
    token_hash    VARCHAR(64)  NOT NULL UNIQUE,
    new_email     VARCHAR(255),
    expires_at    TIMESTAMPTZ  NOT NULL,
    used_at       TIMESTAMPTZ,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT fk_account_tokens_credential FOREIGN KEY (credential_id) REFERENCES credentials (id) ON DELETE CASCADE
);

CREATE INDEX idx_account_tokens_credential ON account_tokens (credential_id, type);
