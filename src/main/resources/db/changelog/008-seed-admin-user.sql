--liquibase formatted sql

--changeset paydemo:008-seed-admin-user
-- Password: Admin@123 (BCrypt encoded)
INSERT INTO users (email, password, full_name, phone, role, active, daily_transfer_limit)
VALUES (
    'admin@paydemo.com',
    '$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy',
    'System Admin',
    '+910000000000',
    'ADMIN',
    true,
    999999999.99
);

INSERT INTO wallets (user_id, balance, currency)
VALUES (1, 0.00, 'INR');
