CREATE TABLE skill_definition (
  id VARCHAR(36) PRIMARY KEY,
  org_id VARCHAR(36) NOT NULL,
  owner_id VARCHAR(36) NOT NULL,
  name VARCHAR(64) NOT NULL,
  display_name VARCHAR(100) NOT NULL,
  description VARCHAR(500) NOT NULL,
  when_to_use VARCHAR(1000),
  category VARCHAR(50),
  visibility VARCHAR(16) NOT NULL,
  status VARCHAR(16) NOT NULL,
  current_version INT,
  pending_version INT,
  created_at DATETIME(6) NOT NULL,
  updated_at DATETIME(6) NOT NULL,
  UNIQUE KEY uk_skill_org_name (org_id, name),
  KEY idx_skill_owner (owner_id),
  KEY idx_skill_status (org_id, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE skill_version (
  id VARCHAR(36) PRIMARY KEY,
  skill_id VARCHAR(36) NOT NULL,
  version INT NOT NULL,
  content LONGTEXT NOT NULL,
  change_note VARCHAR(500),
  status VARCHAR(16) NOT NULL,
  review_comment VARCHAR(500),
  created_by VARCHAR(36) NOT NULL,
  created_at DATETIME(6) NOT NULL,
  published_at DATETIME(6),
  UNIQUE KEY uk_skill_version (skill_id, version),
  CONSTRAINT fk_skill_version_skill FOREIGN KEY (skill_id) REFERENCES skill_definition(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE skill_resource (
  id VARCHAR(36) PRIMARY KEY,
  version_id VARCHAR(36) NOT NULL,
  file_name VARCHAR(255) NOT NULL,
  mime_type VARCHAR(120) NOT NULL,
  size_bytes BIGINT NOT NULL,
  content LONGBLOB NOT NULL,
  created_at DATETIME(6) NOT NULL,
  CONSTRAINT fk_skill_resource_version FOREIGN KEY (version_id) REFERENCES skill_version(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
