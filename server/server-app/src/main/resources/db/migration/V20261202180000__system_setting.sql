CREATE TABLE system_setting (
  org_id VARCHAR(36) NOT NULL,
  setting_key VARCHAR(100) NOT NULL,
  setting_value VARCHAR(1000) NOT NULL,
  updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (org_id, setting_key)
);

INSERT INTO system_setting (org_id, setting_key, setting_value)
VALUES ('00000000-0000-0000-0000-000000000001', 'knowledge.rag.threshold', '0.65')
ON DUPLICATE KEY UPDATE setting_key = VALUES(setting_key);
