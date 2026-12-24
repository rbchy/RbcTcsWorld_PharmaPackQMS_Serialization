-- Phase 9: user administration.
-- Flyway applies this file by itself when the backend starts. Never edit it once released: add a new V10__... file instead.
-- must_change_password: an administrator set the password, so its owner has to choose a new one before anything else.
-- token_version: raised to end every open session of the user (password changed or reset, user disabled).
ALTER TABLE users ADD COLUMN must_change_password BOOLEAN DEFAULT FALSE NOT NULL;
ALTER TABLE users ADD COLUMN token_version INT DEFAULT 0 NOT NULL;
