package com.deepersonal.deepersonal.server.model.analytics;

import java.time.Instant;
import java.util.List;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/** Persistence for workbench questions and usage analytics. */
@Mapper
public interface WorkbenchMapper {

  /**
   * Reads a user's department snapshot.
   *
   * @param orgId organization id
   * @param userId user id
   * @return department id, or null
   */
  @Select("SELECT department_id FROM app_user WHERE org_id = #{orgId} AND id = #{userId}")
  String findDepartment(@Param("orgId") String orgId, @Param("userId") String userId);

  /** Inserts one question event. */
  @Insert("""
      INSERT INTO qa_event
        (id, org_id, user_id, department_id, question_text, question_hash, asked_at,
         knowledge_hit, answer_source)
      VALUES
        (#{id}, #{orgId}, #{userId}, #{departmentId}, #{questionText}, #{questionHash}, #{askedAt},
         #{knowledgeHit}, #{answerSource})
      """)
  void insertEvent(
      @Param("id") String id,
      @Param("orgId") String orgId,
      @Param("userId") String userId,
      @Param("departmentId") String departmentId,
      @Param("questionText") String questionText,
      @Param("questionHash") String questionHash,
      @Param("askedAt") Instant askedAt,
      @Param("knowledgeHit") boolean knowledgeHit,
      @Param("answerSource") String answerSource);

  /**
   * Counts ready documents.
   *
   * @param orgId organization id
   * @param from inclusive start
   * @param to exclusive end
   * @return document count
   */
  @Select("""
      SELECT COUNT(*) FROM knowledge_document d
      JOIN knowledge_base kb ON kb.id = d.knowledge_base_id
      WHERE kb.org_id = #{orgId} AND d.status = 'READY'
        AND (#{userId} IS NULL
             OR kb.owner_id = #{userId}
             OR kb.visibility IN ('PUBLIC', 'ORGANIZATION')
             OR (kb.visibility = 'DEPARTMENT'
                 AND kb.department_id = (SELECT department_id FROM app_user WHERE id = #{userId})))
        AND (#{from} IS NULL OR d.created_at >= #{from})
        AND (#{to} IS NULL OR d.created_at < #{to})
      """)
  long countDocuments(
      @Param("orgId") String orgId,
      @Param("userId") String userId,
      @Param("from") Instant from,
      @Param("to") Instant to);

  /**
   * Counts question events.
   *
   * @param orgId organization id
   * @param from inclusive start
   * @param to exclusive end
   * @return question count
   */
  @Select("""
      SELECT COUNT(*) FROM qa_event
      WHERE org_id = #{orgId}
        AND (#{userId} IS NULL OR user_id = #{userId})
        AND (#{from} IS NULL OR asked_at >= #{from})
        AND (#{to} IS NULL OR asked_at < #{to})
      """)
  long countQuestions(
      @Param("orgId") String orgId,
      @Param("userId") String userId,
      @Param("from") Instant from,
      @Param("to") Instant to);

  /**
   * Counts feedback of one type.
   *
   * @param orgId organization id
   * @param from inclusive start
   * @param to exclusive end
   * @param feedback feedback value
   * @return feedback count
   */
  @Select("""
      SELECT COUNT(*) FROM qa_event
      WHERE org_id = #{orgId} AND feedback = #{feedback}
        AND (#{userId} IS NULL OR user_id = #{userId})
        AND (#{from} IS NULL OR feedback_at >= #{from})
        AND (#{to} IS NULL OR feedback_at < #{to})
      """)
  long countFeedback(
      @Param("orgId") String orgId,
      @Param("userId") String userId,
      @Param("from") Instant from,
      @Param("to") Instant to,
      @Param("feedback") String feedback);

  /**
   * Weekly trend rows.
   *
   * @param orgId organization id
   * @param from inclusive start
   * @return weekly rows
   */
  @Select("""
      SELECT DATE_SUB(DATE(asked_at), INTERVAL WEEKDAY(asked_at) DAY) AS week_start,
             COUNT(*) AS questions,
             SUM(CASE WHEN feedback IS NOT NULL THEN 1 ELSE 0 END) AS feedback_count,
             SUM(CASE WHEN knowledge_hit = FALSE THEN 1 ELSE 0 END) AS misses
      FROM qa_event
      WHERE org_id = #{orgId} AND asked_at >= #{from}
        AND (#{userId} IS NULL OR user_id = #{userId})
      GROUP BY week_start
      ORDER BY week_start
      """)
  List<WeekRow> weeklyTrend(
      @Param("orgId") String orgId,
      @Param("userId") String userId,
      @Param("from") Instant from);

  /**
   * Department usage rows.
   *
   * @param orgId organization id
   * @param from inclusive start
   * @param to exclusive end
   * @param limit maximum rows
   * @return department rows
   */
  @Select("""
      SELECT COALESCE(d.name, '未分配部门') AS department_name,
             COUNT(*) AS questions,
             COUNT(DISTINCT q.user_id) AS users
      FROM qa_event q
      LEFT JOIN department d ON d.id = q.department_id
      WHERE q.org_id = #{orgId}
        AND (#{userId} IS NULL OR q.user_id = #{userId})
        AND (#{from} IS NULL OR q.asked_at >= #{from})
        AND (#{to} IS NULL OR q.asked_at < #{to})
      GROUP BY q.department_id, d.name
      ORDER BY questions DESC
      LIMIT #{limit}
      """)
  List<DepartmentRow> departments(
      @Param("orgId") String orgId,
      @Param("userId") String userId,
      @Param("from") Instant from,
      @Param("to") Instant to,
      @Param("limit") int limit);

  /**
   * Most frequent normalized questions.
   *
   * @param orgId organization id
   * @param from inclusive start
   * @param to exclusive end
   * @param limit maximum rows
   * @return question rows
   */
  @Select("""
      SELECT MIN(question_text) AS question_text, question_hash, COUNT(*) AS questions
      FROM qa_event
      WHERE org_id = #{orgId}
        AND (#{userId} IS NULL OR user_id = #{userId})
        AND (#{from} IS NULL OR asked_at >= #{from})
        AND (#{to} IS NULL OR asked_at < #{to})
      GROUP BY question_hash
      ORDER BY questions DESC
      LIMIT #{limit}
      """)
  List<QuestionRow> topQuestions(
      @Param("orgId") String orgId,
      @Param("userId") String userId,
      @Param("from") Instant from,
      @Param("to") Instant to,
      @Param("limit") int limit);

  /** Weekly aggregate row. */
  class WeekRow {
    private String weekStart;
    private long questions;
    private long feedbackCount;
    private long misses;
    public String getWeekStart() { return weekStart; }
    public void setWeekStart(String value) { weekStart = value; }
    public long getQuestions() { return questions; }
    public void setQuestions(long value) { questions = value; }
    public long getFeedbackCount() { return feedbackCount; }
    public void setFeedbackCount(long value) { feedbackCount = value; }
    public long getMisses() { return misses; }
    public void setMisses(long value) { misses = value; }
  }

  /** Department aggregate row. */
  class DepartmentRow {
    private String departmentName;
    private long questions;
    private long users;
    public String getDepartmentName() { return departmentName; }
    public void setDepartmentName(String value) { departmentName = value; }
    public long getQuestions() { return questions; }
    public void setQuestions(long value) { questions = value; }
    public long getUsers() { return users; }
    public void setUsers(long value) { users = value; }
  }

  /** Question aggregate row. */
  class QuestionRow {
    private String questionText;
    private String questionHash;
    private long questions;
    public String getQuestionText() { return questionText; }
    public void setQuestionText(String value) { questionText = value; }
    public String getQuestionHash() { return questionHash; }
    public void setQuestionHash(String value) { questionHash = value; }
    public long getQuestions() { return questions; }
    public void setQuestions(long value) { questions = value; }
  }
}
