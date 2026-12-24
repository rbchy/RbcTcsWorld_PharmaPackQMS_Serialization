-- Phase 11: yield limits per product, and a lock after repeated wrong passwords.
-- Flyway applies this file by itself when the backend starts. Never edit it once released: add a new V12__... file instead.
-- Both NULL: the general limits of the application apply.
ALTER TABLE products ADD COLUMN yield_min DECIMAL(6,2);
ALTER TABLE products ADD COLUMN yield_max DECIMAL(6,2);
-- Kept apart from users, and without a foreign key, on purpose: a wrong signature password is counted in its own transaction
-- while the refused action still holds a lock on the row of its user.
CREATE TABLE login_locks(user_id BIGINT PRIMARY KEY,failed INT NOT NULL,locked_until DATETIME);
INSERT INTO login_locks(user_id,failed) SELECT id,0 FROM users;
