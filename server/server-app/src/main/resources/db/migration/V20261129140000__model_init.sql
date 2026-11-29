CREATE TABLE model_provider (
  id CHAR(36) NOT NULL,
  org_id CHAR(36) NOT NULL,
  kind VARCHAR(32) NOT NULL,
  name VARCHAR(200) NOT NULL,
  base_url VARCHAR(500) NOT NULL,
  api_key_ciphertext TEXT NULL,
  key_version INT NOT NULL DEFAULT 1,
  enabled BOOLEAN NOT NULL DEFAULT TRUE,
  created_at TIMESTAMP(6) NOT NULL,
  updated_at TIMESTAMP(6) NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_model_provider_org_name (org_id, name),
  KEY idx_model_provider_org (org_id),
  CONSTRAINT fk_model_provider_org FOREIGN KEY (org_id) REFERENCES org (id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE model (
  id CHAR(36) NOT NULL,
  provider_id CHAR(36) NOT NULL,
  upstream_name VARCHAR(200) NOT NULL,
  display_name VARCHAR(200) NOT NULL,
  context_window INT NOT NULL,
  max_output_tokens INT NOT NULL,
  capabilities JSON NOT NULL,
  enabled BOOLEAN NOT NULL DEFAULT TRUE,
  created_at TIMESTAMP(6) NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_model_provider_upstream (provider_id, upstream_name),
  KEY idx_model_provider (provider_id),
  CONSTRAINT fk_model_provider FOREIGN KEY (provider_id) REFERENCES model_provider (id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci;
