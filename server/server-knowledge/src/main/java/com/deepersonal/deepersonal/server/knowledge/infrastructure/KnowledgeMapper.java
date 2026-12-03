package com.deepersonal.deepersonal.server.knowledge.infrastructure;

import java.time.Instant;
import java.util.List;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/** MyBatis persistence for knowledge bases, documents, and chunks. */
@Mapper
public interface KnowledgeMapper {

  /**
   * Reads the current actor's department and admin membership.
   *
   * @param orgId organization id
   * @param userId user id
   * @return actor row, or null
   */
  @Select("""
      SELECT u.id, u.org_id, u.department_id,
             EXISTS(SELECT 1 FROM app_user_role ur JOIN app_role r ON r.id = ur.role_id
                    WHERE ur.user_id = u.id AND r.code = 'ADMIN') AS is_admin
      FROM app_user u
      WHERE u.org_id = #{orgId} AND u.id = #{userId}
      """)
  KnowledgeUserRow findUser(@Param("orgId") String orgId, @Param("userId") String userId);

  /**
   * Lists active knowledge bases in one organization.
   *
   * @param orgId organization id
   * @return rows ordered by update time
   */
  @Select("""
      SELECT kb.id, kb.org_id, kb.department_id, kb.owner_id,
             owner.display_name AS owner_name, d.name AS department_name,
             kb.name, kb.description, kb.visibility, kb.status,
             (SELECT COUNT(*) FROM knowledge_document doc
              WHERE doc.knowledge_base_id = kb.id AND doc.status <> 'DELETED') AS document_count,
             kb.updated_at
      FROM knowledge_base kb
      JOIN app_user owner ON owner.id = kb.owner_id
      LEFT JOIN department d ON d.id = kb.department_id
      WHERE kb.org_id = #{orgId} AND kb.status = 'ACTIVE'
      ORDER BY kb.updated_at DESC
      """)
  List<KnowledgeBaseRow> findBases(@Param("orgId") String orgId);

  /**
   * Finds one active knowledge base.
   *
   * @param orgId organization id
   * @param id knowledge base id
   * @return row, or null
   */
  @Select("""
      SELECT kb.id, kb.org_id, kb.department_id, kb.owner_id,
             owner.display_name AS owner_name, d.name AS department_name,
             kb.name, kb.description, kb.visibility, kb.status,
             (SELECT COUNT(*) FROM knowledge_document doc
              WHERE doc.knowledge_base_id = kb.id AND doc.status <> 'DELETED') AS document_count,
             kb.updated_at
      FROM knowledge_base kb
      JOIN app_user owner ON owner.id = kb.owner_id
      LEFT JOIN department d ON d.id = kb.department_id
      WHERE kb.org_id = #{orgId} AND kb.id = #{id} AND kb.status = 'ACTIVE'
      """)
  KnowledgeBaseRow findBase(@Param("orgId") String orgId, @Param("id") String id);

  /**
   * Inserts one knowledge base.
   *
   * @param id knowledge base id
   * @param orgId organization id
   * @param departmentId owning department
   * @param ownerId owner user id
   * @param name name
   * @param description description
   * @param visibility sharing scope
   * @param now creation instant
   */
  @Insert("""
      INSERT INTO knowledge_base
        (id, org_id, department_id, owner_id, name, description, visibility, status, created_at, updated_at)
      VALUES
        (#{id}, #{orgId}, #{departmentId}, #{ownerId}, #{name}, #{description}, #{visibility}, 'ACTIVE', #{now}, #{now})
      """)
  void insertBase(
      @Param("id") String id,
      @Param("orgId") String orgId,
      @Param("departmentId") String departmentId,
      @Param("ownerId") String ownerId,
      @Param("name") String name,
      @Param("description") String description,
      @Param("visibility") String visibility,
      @Param("now") Instant now);

  /**
   * Updates one knowledge base.
   *
   * @param orgId organization id
   * @param id knowledge base id
   * @param name name
   * @param description description
   * @param visibility sharing scope
   * @param now update instant
   * @return affected rows
   */
  @Update("""
      UPDATE knowledge_base
      SET name = #{name}, description = #{description}, visibility = #{visibility}, updated_at = #{now}
      WHERE org_id = #{orgId} AND id = #{id} AND status = 'ACTIVE'
      """)
  int updateBase(
      @Param("orgId") String orgId,
      @Param("id") String id,
      @Param("name") String name,
      @Param("description") String description,
      @Param("visibility") String visibility,
      @Param("now") Instant now);

  /**
   * Soft-deletes one knowledge base and its documents.
   *
   * @param orgId organization id
   * @param id knowledge base id
   * @param now deletion instant
   * @return affected rows
   */
  @Update("""
      UPDATE knowledge_base
      SET status = 'DELETED', updated_at = #{now}
      WHERE org_id = #{orgId} AND id = #{id} AND status = 'ACTIVE'
      """)
  int deleteBase(@Param("orgId") String orgId, @Param("id") String id, @Param("now") Instant now);

  @Update("""
      UPDATE knowledge_document
      SET status = 'DELETED', updated_at = #{now}
      WHERE knowledge_base_id = #{baseId} AND status <> 'DELETED'
      """)
  void deleteBaseDocuments(@Param("baseId") String baseId, @Param("now") Instant now);

  /**
   * Lists documents in a knowledge base.
   *
   * @param baseId knowledge base id
   * @return documents ordered newest first
   */
  @Select("""
      SELECT doc.id, doc.knowledge_base_id, doc.org_id, doc.uploaded_by,
             uploader.display_name AS uploader_name, doc.file_name, doc.mime_type,
             doc.size_bytes, doc.storage_key, doc.status, doc.chunk_count,
             doc.failure_reason, doc.created_at, doc.updated_at
      FROM knowledge_document doc
      JOIN app_user uploader ON uploader.id = doc.uploaded_by
      WHERE doc.knowledge_base_id = #{baseId} AND doc.status <> 'DELETED'
      ORDER BY doc.created_at DESC
      """)
  List<KnowledgeDocumentRow> findDocuments(@Param("baseId") String baseId);

  /**
   * Finds one document.
   *
   * @param id document id
   * @return row, or null
   */
  @Select("""
      SELECT doc.id, doc.knowledge_base_id, doc.org_id, doc.uploaded_by,
             uploader.display_name AS uploader_name, doc.file_name, doc.mime_type,
             doc.size_bytes, doc.storage_key, doc.status, doc.chunk_count,
             doc.failure_reason, doc.created_at, doc.updated_at
      FROM knowledge_document doc
      JOIN app_user uploader ON uploader.id = doc.uploaded_by
      WHERE doc.id = #{id}
      """)
  KnowledgeDocumentRow findDocument(@Param("id") String id);

  /**
   * Inserts one document in PARSING state.
   *
   * @param id document id
   * @param baseId knowledge base id
   * @param orgId organization id
   * @param uploadedBy uploader id
   * @param fileName file name
   * @param mimeType MIME type
   * @param sizeBytes file size
   * @param storageKey storage key
   * @param now upload instant
   */
  @Insert("""
      INSERT INTO knowledge_document
        (id, knowledge_base_id, org_id, uploaded_by, file_name, mime_type, size_bytes,
         storage_key, status, chunk_count, created_at, updated_at)
      VALUES
        (#{id}, #{baseId}, #{orgId}, #{uploadedBy}, #{fileName}, #{mimeType}, #{sizeBytes},
         #{storageKey}, 'PARSING', 0, #{now}, #{now})
      """)
  void insertDocument(
      @Param("id") String id,
      @Param("baseId") String baseId,
      @Param("orgId") String orgId,
      @Param("uploadedBy") String uploadedBy,
      @Param("fileName") String fileName,
      @Param("mimeType") String mimeType,
      @Param("sizeBytes") long sizeBytes,
      @Param("storageKey") String storageKey,
      @Param("now") Instant now);

  /**
   * Updates parse state.
   *
   * @param id document id
   * @param status new status
   * @param chunkCount chunk count
   * @param failureReason optional failure reason
   * @param now update instant
   */
  @Update("""
      UPDATE knowledge_document
      SET status = #{status}, chunk_count = #{chunkCount},
          failure_reason = #{failureReason}, updated_at = #{now}
      WHERE id = #{id}
      """)
  void updateDocumentState(
      @Param("id") String id,
      @Param("status") String status,
      @Param("chunkCount") int chunkCount,
      @Param("failureReason") String failureReason,
      @Param("now") Instant now);

  /**
   * Soft-deletes one document.
   *
   * @param baseId knowledge base id
   * @param id document id
   * @param now deletion instant
   * @return affected rows
   */
  @Update("""
      UPDATE knowledge_document
      SET status = 'DELETED', updated_at = #{now}
      WHERE knowledge_base_id = #{baseId} AND id = #{id} AND status <> 'DELETED'
      """)
  int deleteDocument(@Param("baseId") String baseId, @Param("id") String id, @Param("now") Instant now);

  /**
   * Replaces chunks for a document.
   *
   * @param documentId document id
   */
  @Delete("DELETE FROM knowledge_chunk WHERE document_id = #{documentId}")
  void deleteChunks(@Param("documentId") String documentId);

  /**
   * Inserts one chunk.
   *
   * @param id chunk id
   * @param documentId document id
   * @param orgId organization id
   * @param index zero-based index
   * @param content chunk text
   * @param tokenCount approximate token count
   * @param now creation instant
   */
  @Insert("""
      INSERT INTO knowledge_chunk
        (id, document_id, org_id, chunk_index, content, token_count, embedding, embedding_model, embedding_dimension, created_at)
      VALUES
        (#{id}, #{documentId}, #{orgId}, #{index}, #{content}, #{tokenCount}, #{embedding}, #{embeddingModel}, #{dimension}, #{now})
      """)
  void insertChunk(
      @Param("id") String id,
      @Param("documentId") String documentId,
      @Param("orgId") String orgId,
      @Param("index") int index,
      @Param("content") String content,
      @Param("tokenCount") int tokenCount,
      @Param("embedding") String embedding,
      @Param("embeddingModel") String embeddingModel,
      @Param("dimension") Integer dimension,
      @Param("now") Instant now);

  /**
   * Finds embedded chunks for vector scoring.
   *
   * @param orgId organization id
   * @param limit maximum rows
   * @return embedded chunks
   */
  @Select("""
      SELECT kb.id AS base_id, kb.name AS base_name, kb.visibility, kb.owner_id, kb.department_id,
             d.id AS document_id, d.file_name, c.id AS chunk_id, c.chunk_index, c.content, c.embedding
      FROM knowledge_chunk c
      JOIN knowledge_document d ON d.id = c.document_id
      JOIN knowledge_base kb ON kb.id = d.knowledge_base_id
      WHERE kb.org_id = #{orgId} AND kb.status = 'ACTIVE' AND d.status = 'READY'
        AND c.embedding IS NOT NULL
      LIMIT #{limit}
      """)
  List<KnowledgeEmbeddingRow> findEmbeddingCandidates(@Param("orgId") String orgId, @Param("limit") int limit);

  /**
   * Finds chunks that still need an embedding.
   *
   * @param orgId organization id
   * @param limit maximum rows
   * @return chunks without embeddings
   */
  @Select("""
      SELECT c.id, c.content
      FROM knowledge_chunk c
      JOIN knowledge_document d ON d.id = c.document_id
      JOIN knowledge_base kb ON kb.id = d.knowledge_base_id
      WHERE kb.org_id = #{orgId} AND d.status = 'READY' AND c.embedding IS NULL
      LIMIT #{limit}
      """)
  List<KnowledgeChunkEmbeddingRow> findChunksWithoutEmbedding(
      @Param("orgId") String orgId,
      @Param("limit") int limit);

  /**
   * Stores one chunk embedding.
   *
   * @param id chunk id
   * @param embedding serialized vector
   * @param model embedding model
   * @param dimension vector dimension
   */
  @Update("""
      UPDATE knowledge_chunk
      SET embedding = #{embedding}, embedding_model = #{model}, embedding_dimension = #{dimension}
      WHERE id = #{id}
      """)
  int updateChunkEmbedding(
      @Param("id") String id,
      @Param("embedding") String embedding,
      @Param("model") String model,
      @Param("dimension") int dimension);

  /**
   * Counts chunks for one organization.
   *
   * @param orgId organization id
   * @return chunk count
   */
  @Select("""
      SELECT COUNT(*) FROM knowledge_chunk c
      JOIN knowledge_document d ON d.id = c.document_id
      JOIN knowledge_base kb ON kb.id = d.knowledge_base_id
      WHERE kb.org_id = #{orgId} AND d.status = 'READY'
      """)
  long countChunks(@Param("orgId") String orgId);

  /**
   * Counts embedded chunks for one organization.
   *
   * @param orgId organization id
   * @return embedded chunk count
   */
  @Select("""
      SELECT COUNT(*) FROM knowledge_chunk c
      JOIN knowledge_document d ON d.id = c.document_id
      JOIN knowledge_base kb ON kb.id = d.knowledge_base_id
      WHERE kb.org_id = #{orgId} AND d.status = 'READY' AND c.embedding IS NOT NULL
      """)
  long countEmbeddedChunks(@Param("orgId") String orgId);

  /**
   * Finds chunk text matching a query across active knowledge bases.
   *
   * @param orgId organization id
   * @param query search text
   * @param limit maximum rows
   * @return matching chunk rows
   */
  @Select("""
      SELECT kb.id AS base_id, kb.name AS base_name, kb.visibility, kb.owner_id, kb.department_id,
             d.id AS document_id, d.file_name, c.id AS chunk_id, c.chunk_index, c.content
      FROM knowledge_chunk c
      JOIN knowledge_document d ON d.id = c.document_id
      JOIN knowledge_base kb ON kb.id = d.knowledge_base_id
      WHERE kb.org_id = #{orgId} AND kb.status = 'ACTIVE' AND d.status = 'READY'
        AND c.content LIKE CONCAT('%', #{query}, '%')
      ORDER BY kb.updated_at DESC, d.created_at DESC
      LIMIT #{limit}
      """)
  List<KnowledgeSearchRow> searchChunks(
      @Param("orgId") String orgId,
      @Param("query") String query,
      @Param("limit") int limit);
}
