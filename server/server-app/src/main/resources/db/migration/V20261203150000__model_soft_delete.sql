ALTER TABLE model
  ADD COLUMN deleted_at TIMESTAMP(6) NULL,
  ADD KEY idx_model_deleted_at (deleted_at);
