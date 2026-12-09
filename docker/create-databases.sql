-- Отдельная БД на каждый сервис. Запускается сервисом postgres-init при каждом старте
-- и создаёт только те базы, которых ещё нет (подходит и для уже существующего тома).
SELECT 'CREATE DATABASE authservice' WHERE NOT EXISTS (SELECT FROM pg_database WHERE datname = 'authservice')\gexec
SELECT 'CREATE DATABASE groupservice' WHERE NOT EXISTS (SELECT FROM pg_database WHERE datname = 'groupservice')\gexec
SELECT 'CREATE DATABASE transactionservice' WHERE NOT EXISTS (SELECT FROM pg_database WHERE datname = 'transactionservice')\gexec
