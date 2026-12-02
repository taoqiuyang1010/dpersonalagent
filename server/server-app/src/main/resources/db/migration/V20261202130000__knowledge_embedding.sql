ALTER TABLE knowledge_chunk
  ADD COLUMN embedding LONGTEXT NULL,
  ADD COLUMN embedding_model VARCHAR(100) NULL,
  ADD COLUMN embedding_dimension INT NULL,
  ADD KEY idx_knowledge_chunk_embedding_present (embedding_dimension);
