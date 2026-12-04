-- Set @admin_email, @admin_name, @admin_password_hash and @admin_role in this session first.
SET @seed_email = LOWER(TRIM(@admin_email));
SET @seed_name = TRIM(@admin_name);
SET @seed_valid = COALESCE(
  CHAR_LENGTH(@seed_email) <= 255
  AND REGEXP_LIKE(@seed_email, '^[^[:space:]@]+@[^[:space:]@]+$', 'c')
  AND CHAR_LENGTH(@seed_name) BETWEEN 1 AND 100
  AND REGEXP_LIKE(@admin_password_hash, '^[$]2[aby][$](0[4-9]|[12][0-9]|3[01])[$][./A-Za-z0-9]{53}$', 'c')
  AND BINARY @admin_role IN ('ADMIN', 'SUPER_ADMIN'),
  0
);

INSERT INTO nirvana_auth.admins (uuid, email, password, name, role, status)
SELECT UUID(), @seed_email, @admin_password_hash, @seed_name, @admin_role, 'ACTIVE'
WHERE @seed_valid = 1
  AND NOT EXISTS (SELECT 1 FROM nirvana_auth.admins WHERE email = @seed_email)
ON DUPLICATE KEY UPDATE uuid = admins.uuid;

SET @seed_inserted = ROW_COUNT();
SELECT CASE
  WHEN @seed_valid = 0 THEN 'INVALID_INPUT'
  WHEN @seed_inserted = 1 THEN 'CREATED'
  WHEN EXISTS (SELECT 1 FROM nirvana_auth.admins WHERE email = @seed_email) THEN 'ALREADY_EXISTS'
  ELSE 'NOT_CREATED'
END AS seed_result;

SET @admin_password_hash = NULL;
