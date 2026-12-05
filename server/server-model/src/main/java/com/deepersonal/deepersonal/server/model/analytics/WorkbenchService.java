package com.deepersonal.deepersonal.server.model.analytics;

import com.deepersonal.deepersonal.server.model.analytics.WorkbenchDto.DepartmentUsage;
import com.deepersonal.deepersonal.server.model.analytics.WorkbenchDto.QuestionUsage;
import com.deepersonal.deepersonal.server.model.analytics.WorkbenchDto.Summary;
import com.deepersonal.deepersonal.server.model.analytics.WorkbenchDto.TrendPoint;
import com.deepersonal.deepersonal.server.model.analytics.WorkbenchDto.WorkbenchView;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;

/** Records question events and builds the admin workbench view. */
@Service
public class WorkbenchService {

  private final WorkbenchMapper mapper;

  /** @param mapper workbench mapper */
  public WorkbenchService(WorkbenchMapper mapper) {
    this.mapper = mapper;
  }

  /**
   * Records one question after retrieval.
   *
   * @param orgId organization id
   * @param userId user id
   * @param question question text
   * @param knowledgeHit whether an accessible knowledge source was used
   * @param answerSource source marker
   */
  public void recordQuestion(String orgId, String userId, String question, boolean knowledgeHit, String answerSource) {
    if (question == null || question.isBlank()) return;
    String text = question.trim();
    if (text.length() > 2000) text = text.substring(0, 2000);
    mapper.insertEvent(
        UUID.randomUUID().toString(),
        orgId,
        userId,
        mapper.findDepartment(orgId, userId),
        text,
        hash(text),
        Instant.now(),
        knowledgeHit,
        answerSource);
  }

  /**
   * Builds the workbench view.
   *
   * @param orgId organization id
   * @param from inclusive start date
   * @param to inclusive end date
   * @return workbench data
   */
  public WorkbenchView view(String orgId, LocalDate from, LocalDate to) {
    return view(orgId, from, to, null);
  }

  /**
   * Builds the workbench view for an organization or one user.
   *
   * @param orgId organization id
   * @param from inclusive start date
   * @param to inclusive end date
   * @param userId optional user filter
   * @return workbench data
   */
  public WorkbenchView view(String orgId, LocalDate from, LocalDate to, String userId) {
    LocalDate end = to == null ? LocalDate.now() : to;
    LocalDate start = from == null ? end.minusDays(6) : from;
    if (start.isAfter(end)) start = end.minusDays(6);
    ZoneId zone = ZoneId.systemDefault();
    Instant startAt = start.atStartOfDay(zone).toInstant();
    Instant endAt = end.plusDays(1).atStartOfDay(zone).toInstant();
    long days = java.time.temporal.ChronoUnit.DAYS.between(start, end) + 1;
    Instant prevStart = start.minusDays(days).atStartOfDay(zone).toInstant();
    Instant prevEnd = startAt;

    long documents = mapper.countDocuments(orgId, userId, null, null);
    long documentsCurrent = mapper.countDocuments(orgId, userId, startAt, endAt);
    long documentsPrevious = mapper.countDocuments(orgId, userId, prevStart, prevEnd);
    long questions = mapper.countQuestions(orgId, userId, startAt, endAt);
    long questionsPrevious = mapper.countQuestions(orgId, userId, prevStart, prevEnd);
    long positive = mapper.countFeedback(orgId, userId, startAt, endAt, "POSITIVE");
    long negative = mapper.countFeedback(orgId, userId, startAt, endAt, "NEGATIVE");
    long feedback = positive + negative;
    Double usefulRate = feedback == 0 ? null : (double) positive / feedback * 100;

    Summary summary = new Summary(
        documents,
        delta(documentsCurrent, documentsPrevious),
        questions,
        delta(questions, questionsPrevious),
        feedback,
        usefulRate);

    LocalDate currentMonday = LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    LocalDate firstMonday = currentMonday.minusWeeks(7);
    List<TrendPoint> trend = new ArrayList<>();
    Map<String, WorkbenchMapper.WeekRow> weeks = new LinkedHashMap<>();
    for (WorkbenchMapper.WeekRow row : mapper.weeklyTrend(orgId, userId, firstMonday.atStartOfDay(zone).toInstant())) {
      weeks.put(row.getWeekStart(), row);
    }
    for (int index = 0; index < 8; index++) {
      LocalDate week = firstMonday.plusWeeks(index);
      String key = week.toString();
      WorkbenchMapper.WeekRow row = weeks.get(key);
      trend.add(new TrendPoint(
          key,
          row == null ? 0 : row.getQuestions(),
          row == null ? 0 : row.getFeedbackCount(),
          row == null ? 0 : row.getMisses()));
    }

    List<DepartmentUsage> departments = mapper.departments(orgId, userId, startAt, endAt, 5).stream()
        .map(row -> new DepartmentUsage(row.getDepartmentName(), row.getQuestions(), row.getUsers()))
        .toList();
    List<QuestionUsage> topQuestions = mapper.topQuestions(orgId, userId, startAt, endAt, 5).stream()
        .map(row -> new QuestionUsage(truncate(row.getQuestionText()), row.getQuestions()))
        .toList();
    return new WorkbenchView(summary, trend, departments, topQuestions);
  }

  private static Double delta(long current, long previous) {
    if (previous == 0) return current == 0 ? 0.0 : null;
    return (double) (current - previous) / previous * 100;
  }

  private static String truncate(String value) {
    if (value == null) return "";
    String compact = value.replaceAll("\\s+", " ").trim();
    return compact.length() > 80 ? compact.substring(0, 80) + "…" : compact;
  }

  private static String hash(String text) {
    try {
      MessageDigest digest = MessageDigest.getInstance("SHA-256");
      return HexFormat.of().formatHex(digest.digest(text.getBytes(StandardCharsets.UTF_8)));
    } catch (Exception error) {
      return Integer.toHexString(text.hashCode());
    }
  }
}
