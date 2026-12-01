CREATE TABLE department (
  id CHAR(36) NOT NULL,
  org_id CHAR(36) NOT NULL,
  parent_id CHAR(36) NULL,
  name VARCHAR(100) NOT NULL,
  code VARCHAR(50) NULL,
  sort_order INT NOT NULL DEFAULT 100,
  status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
  created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (id),
  UNIQUE KEY uk_department_org_code (org_id, code),
  UNIQUE KEY uk_department_parent_name (org_id, parent_id, name),
  KEY idx_department_org_parent (org_id, parent_id),
  CONSTRAINT fk_department_org FOREIGN KEY (org_id) REFERENCES org (id),
  CONSTRAINT fk_department_parent FOREIGN KEY (parent_id) REFERENCES department (id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci;

INSERT INTO department (id, org_id, parent_id, name, code, sort_order, status)
SELECT UUID(), id, NULL, name, 'ROOT', 0, 'ACTIVE'
FROM org;

ALTER TABLE app_user
  ADD COLUMN department_id CHAR(36) NULL AFTER org_id,
  ADD COLUMN deleted_at TIMESTAMP(6) NULL AFTER status,
  ADD KEY idx_app_user_department (department_id),
  ADD CONSTRAINT fk_app_user_department FOREIGN KEY (department_id) REFERENCES department (id);

UPDATE app_user u
JOIN department d ON d.org_id = u.org_id AND d.parent_id IS NULL
SET u.department_id = d.id;
