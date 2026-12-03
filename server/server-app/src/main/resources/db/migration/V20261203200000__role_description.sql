ALTER TABLE app_role
  ADD COLUMN description VARCHAR(500) NULL AFTER name;

UPDATE app_role SET description = '系统内置管理角色' WHERE code = 'ADMIN' AND description IS NULL;
UPDATE app_role SET description = '系统内置普通角色' WHERE code = 'USER' AND description IS NULL;
