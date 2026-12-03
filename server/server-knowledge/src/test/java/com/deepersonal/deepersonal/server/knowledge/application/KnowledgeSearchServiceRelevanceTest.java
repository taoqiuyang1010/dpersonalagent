package com.deepersonal.deepersonal.server.knowledge.application;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** Regression coverage for keyword fallback relevance. */
class KnowledgeSearchServiceRelevanceTest {

  @Test
  void rejectsDocumentThatOnlySharesGenericProcessWords() {
    String query = "按照公司管理流程，运维客户出现问题，需要在多长时间内解决";
    String agileGuide = "敏捷实践中的管理流程、问题解决和客户沟通方法";

    assertFalse(KnowledgeSearchService.isKeywordRelevant(query, agileGuide));
  }

  @Test
  void acceptsDocumentWithTheSpecificOperationsTerm() {
    String query = "按照公司管理流程，运维客户出现问题，需要在多长时间内解决";
    String operationsGuide = "运维管理方案：严重等级 1 需在 2 小时内提交故障处理方案";

    assertTrue(KnowledgeSearchService.isKeywordRelevant(query, operationsGuide));
  }

  @Test
  void acceptsContactLookupBySpecificName() {
    assertTrue(KnowledgeSearchService.isKeywordRelevant(
        "陶秋阳的联系方式", "1170153127 陶秋阳 江苏省宿迁市泗阳县众兴镇南园居委会"));
  }
}
