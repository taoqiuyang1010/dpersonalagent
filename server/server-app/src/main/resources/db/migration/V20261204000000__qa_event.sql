CREATE TABLE qa_event (
  id VARCHAR(36) NOT NULL,
  org_id VARCHAR(36) NOT NULL,
  user_id VARCHAR(36) NOT NULL,
  department_id VARCHAR(36) NULL,
  session_id VARCHAR(36) NULL,
  message_id VARCHAR(64) NULL,
  question_text TEXT NOT NULL,
  question_hash CHAR(64) NOT NULL,
  asked_at TIMESTAMP(6) NOT NULL,
  knowledge_hit BOOLEAN NOT NULL DEFAULT FALSE,
  answer_source VARCHAR(32) NULL,
  feedback VARCHAR(16) NULL,
  feedback_at TIMESTAMP(6) NULL,
  PRIMARY KEY (id),
  KEY idx_qa_event_org_time (org_id, asked_at),
  KEY idx_qa_event_org_dept_time (org_id, department_id, asked_at),
  KEY idx_qa_event_org_question_time (org_id, question_hash, asked_at),
  CONSTRAINT fk_qa_event_org FOREIGN KEY (org_id) REFERENCES org (id),
  CONSTRAINT fk_qa_event_user FOREIGN KEY (user_id) REFERENCES app_user (id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci;
