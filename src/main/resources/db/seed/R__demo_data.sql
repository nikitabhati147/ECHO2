-- Demo data, only loaded with the 'dev' profile.
-- "R__" = repeatable: Flyway runs it after all V migrations, and again whenever this file changes,
-- so it must be safe to run twice.
-- Local demo login: demo@echo.local / demo-password
INSERT INTO users (id, email, display_name, password_hash, role, created_at)
SELECT '00000000-0000-0000-0000-000000000001', 'demo@echo.local', 'Demo Student',
       '$2a$10$kAatHLLQyHJjXhzxDljxc.f4.SxorwmkOyW6BKQ1howjrbqTEJ/Eq', 'USER', CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM users WHERE email = 'demo@echo.local');
