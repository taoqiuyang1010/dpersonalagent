ALTER TABLE skill_definition ADD COLUMN deleted_at DATETIME(6) NULL;

ALTER TABLE skill_definition
  ADD COLUMN active_name VARCHAR(140)
    GENERATED ALWAYS AS (IF(deleted_at IS NULL, CONCAT(org_id, ':', name), NULL)) STORED;

ALTER TABLE skill_definition DROP INDEX uk_skill_org_name;

ALTER TABLE skill_definition ADD UNIQUE KEY uk_skill_org_active_name (active_name);
