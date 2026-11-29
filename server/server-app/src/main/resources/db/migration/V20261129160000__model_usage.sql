CREATE TABLE model_usage (
  org_id CHAR(36) NOT NULL,
  user_id CHAR(36) NOT NULL,
  model_id CHAR(36) NOT NULL,
  prompt_tokens BIGINT NOT NULL DEFAULT 0,
  completion_tokens BIGINT NOT NULL DEFAULT 0,
  total_tokens BIGINT NOT NULL DEFAULT 0,
  request_count BIGINT NOT NULL DEFAULT 0,
  updated_at TIMESTAMP(6) NOT NULL,
  PRIMARY KEY (org_id, user_id, model_id),
  KEY idx_model_usage_model (org_id, model_id),
  CONSTRAINT fk_model_usage_org FOREIGN KEY (org_id) REFERENCES org (id),
  CONSTRAINT fk_model_usage_user FOREIGN KEY (user_id) REFERENCES app_user (id),
  CONSTRAINT fk_model_usage_model FOREIGN KEY (model_id) REFERENCES model (id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci;
