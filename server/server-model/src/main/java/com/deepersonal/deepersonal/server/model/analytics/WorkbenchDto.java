package com.deepersonal.deepersonal.server.model.analytics;

import java.util.List;

/** Workbench API payloads. */
public final class WorkbenchDto {

  private WorkbenchDto() {
  }

  /**
   * Workbench response.
   *
   * @param summary KPI summary
   * @param trend eight-week trend
   * @param departments top departments
   * @param questions top questions
   */
  public record WorkbenchView(
      Summary summary,
      List<TrendPoint> trend,
      List<DepartmentUsage> departments,
      List<QuestionUsage> questions) {
  }

  /**
   * KPI summary.
   *
   * @param documents ready documents
   * @param documentsDelta document change percentage vs previous period
   * @param questions question count
   * @param questionsDelta question change percentage vs previous period
   * @param feedbackCount feedback count
   * @param usefulRate useful rate percentage, or null without feedback
   */
  public record Summary(
      long documents,
      Double documentsDelta,
      long questions,
      Double questionsDelta,
      long feedbackCount,
      Double usefulRate) {
  }

  /**
   * One week of activity.
   *
   * @param weekStart Monday date
   * @param questions question count
   * @param feedback feedback count
   * @param misses questions without a knowledge hit
   */
  public record TrendPoint(String weekStart, long questions, long feedback, long misses) {
  }

  /**
   * Department usage row.
   *
   * @param name department name
   * @param questions question count
   * @param users distinct user count
   */
  public record DepartmentUsage(String name, long questions, long users) {
  }

  /**
   * Frequently asked question row.
   *
   * @param text normalized question text
   * @param count occurrence count
   */
  public record QuestionUsage(String text, long count) {
  }
}
