CREATE TABLE model_access_rule (
  id CHAR(36) NOT NULL,
  org_id CHAR(36) NOT NULL,
  model_id CHAR(36) NOT NULL,
  subject_type VARCHAR(16) NOT NULL,
  subject_id CHAR(36) NOT NULL,
  token_quota BIGINT NULL,
  enabled BOOLEAN NOT NULL DEFAULT TRUE,
  created_at TIMESTAMP(6) NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_model_access_rule (org_id, model_id, subject_type, subject_id),
  KEY idx_model_access_rule_subject (org_id, subject_type, subject_id),
  CONSTRAINT fk_model_access_rule_org FOREIGN KEY (org_id) REFERENCES org (id),
  CONSTRAINT fk_model_access_rule_model FOREIGN KEY (model_id) REFERENCES model (id),
  CONSTRAINT ck_model_access_rule_subject CHECK (subject_type IN ('USER', 'ROLE'))
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci;
