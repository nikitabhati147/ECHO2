-- Accounts now need a password, and emails are always stored lower-case
-- so that the UNIQUE constraint also catches Asha@x.com vs asha@x.com.
ALTER TABLE users ALTER COLUMN password_hash SET NOT NULL;
ALTER TABLE users ADD CONSTRAINT ck_users_email_lowercase CHECK (email = LOWER(email));
