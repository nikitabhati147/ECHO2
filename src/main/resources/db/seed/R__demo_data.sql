-- Demo data, only loaded with the 'dev' profile.
-- "R__" = repeatable: Flyway runs it after all V migrations, and again whenever this file changes,
-- so it must be safe to run twice.
-- Local demo login: demo@echo.local / demo-password
INSERT INTO users (id, email, display_name, password_hash, role, created_at)
SELECT '00000000-0000-0000-0000-000000000001', 'demo@echo.local', 'Demo Student',
       '$2a$10$kAatHLLQyHJjXhzxDljxc.f4.SxorwmkOyW6BKQ1howjrbqTEJ/Eq', 'USER', CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM users WHERE email = 'demo@echo.local');

-- Made-up authorities on example.com, a domain reserved for examples, so no real inbox exists.
-- NULL category and locality: they cover everything.
INSERT INTO authorities (id, name, email, level, category, locality, verified, created_at)
SELECT '00000000-0000-0000-0000-0000000000a1', 'Demo Factory Office', 'factory@example.com', 'DIRECT', NULL, NULL, TRUE, CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM authorities WHERE id = '00000000-0000-0000-0000-0000000000a1');
INSERT INTO authorities (id, name, email, level, category, locality, verified, created_at)
SELECT '00000000-0000-0000-0000-0000000000a2', 'Demo Municipal Office', 'municipal@example.com', 'GOVERNMENT', NULL, NULL, TRUE, CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM authorities WHERE id = '00000000-0000-0000-0000-0000000000a2');
INSERT INTO authorities (id, name, email, level, category, locality, verified, created_at)
SELECT '00000000-0000-0000-0000-0000000000a3', 'Demo Green NGO', 'ngo@example.com', 'NGO', NULL, NULL, TRUE, CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM authorities WHERE id = '00000000-0000-0000-0000-0000000000a3');
