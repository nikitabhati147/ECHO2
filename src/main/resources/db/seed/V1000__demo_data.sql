-- Demo data, only loaded with the 'dev' profile.
-- Until authentication lands (Day 2), this user is the author of every new problem.
INSERT INTO users (id, email, display_name, role, created_at)
VALUES ('00000000-0000-0000-0000-000000000001', 'demo@echo.local', 'Demo Student', 'USER', CURRENT_TIMESTAMP);
