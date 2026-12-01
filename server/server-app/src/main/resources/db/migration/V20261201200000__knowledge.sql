CREATE TABLE knowledge_base (
  id CHAR(36) NOT NULL,
  org_id CHAR(36) NOT NULL,
  department_id CHAR(36) NULL,
  owner_id CHAR(36) NOT NULL,
  name VARCHAR(100) NOT NULL,
  description VARCHAR(500) NULL,
  visibility VARCHAR(20) NOT NULL,
  status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
  created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (id),
  KEY idx_knowledge_base_org (org_id, status),
  KEY idx_knowledge_base_owner (owner_id),
  CONSTRAINT fk_knowledge_base_org FOREIGN KEY (org_id) REFERENCES org (id),
  CONSTRAINT fk_knowledge_base_owner FOREIGN KEY (owner_id) REFERENCES app_user (id),
  CONSTRAINT fk_knowledge_base_department FOREIGN KEY (department_id) REFERENCES department (id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE knowledge_document (
  id CHAR(36) NOT NULL,
  knowledge_base_id CHAR(36) NOT NULL,
  org_id CHAR(36) NOT NULL,
  uploaded_by CHAR(36) NOT NULL,
  file_name VARCHAR(255) NOT NULL,
  mime_type VARCHAR(128) NOT NULL,
  size_bytes BIGINT NOT NULL,
  storage_key VARCHAR(500) NOT NULL,
  status VARCHAR(20) NOT NULL,
  chunk_count INT NOT NULL DEFAULT 0,
  failure_reason VARCHAR(500) NULL,
  created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (id),
  KEY idx_knowledge_document_base (knowledge_base_id, status),
  CONSTRAINT fk_knowledge_document_base FOREIGN KEY (knowledge_base_id) REFERENCES knowledge_base (id),
  CONSTRAINT fk_knowledge_document_org FOREIGN KEY (org_id) REFERENCES org (id),
  CONSTRAINT fk_knowledge_document_user FOREIGN KEY (uploaded_by) REFERENCES app_user (id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE knowledge_chunk (
  id CHAR(36) NOT NULL,
  document_id CHAR(36) NOT NULL,
  org_id CHAR(36) NOT NULL,
  chunk_index INT NOT NULL,
  content MEDIUMTEXT NOT NULL,
  token_count INT NOT NULL,
  created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (id),
  KEY idx_knowledge_chunk_document (document_id),
  CONSTRAINT fk_knowledge_chunk_document FOREIGN KEY (document_id) REFERENCES knowledge_document (id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci;
