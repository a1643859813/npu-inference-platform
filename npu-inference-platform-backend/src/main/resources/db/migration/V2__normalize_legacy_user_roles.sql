-- Normalize historical demo users with legacy role values to standard USER role.
UPDATE `user`
SET `role` = 'USER'
WHERE `role` IS NULL OR `role` NOT IN ('ADMIN', 'OPS', 'USER');
