package com.deepersonal.deepersonal.server.knowledge.application;

import com.deepersonal.deepersonal.server.knowledge.domain.KnowledgeBase;
import com.deepersonal.deepersonal.server.knowledge.domain.KnowledgeUser;
import com.deepersonal.deepersonal.server.knowledge.infrastructure.KnowledgeMapper;
import com.deepersonal.deepersonal.server.knowledge.infrastructure.KnowledgeUserRow;
import org.springframework.stereotype.Service;

/** Resolves the signed-in actor and knowledge permissions. */
@Service
public class KnowledgeAccess {

  private final KnowledgeMapper mapper;

  /**
   * Creates the access service.
   *
   * @param mapper knowledge mapper
   */
  public KnowledgeAccess(KnowledgeMapper mapper) {
    this.mapper = mapper;
  }

  /**
   * Resolves a user in the token organization.
   *
   * @param orgId organization id
   * @param userId user id
   * @return actor
   */
  public KnowledgeUser actor(String orgId, String userId) {
    KnowledgeUserRow row = mapper.findUser(orgId, userId);
    if (row == null) throw new IllegalArgumentException("当前用户不存在或不属于该组织");
    return new KnowledgeUser(row.getId(), row.getOrgId(), row.getDepartmentId(), Boolean.TRUE.equals(row.getAdmin()));
  }

  /**
   * Checks whether an actor may read a base.
   *
   * @param user actor
   * @param base base
   * @return true when readable
   */
  public boolean canRead(KnowledgeUser user, KnowledgeBase base) {
    if (user.admin() || base.ownerId().equals(user.id())) return true;
    return switch (base.visibility()) {
      case "PUBLIC", "ORGANIZATION" -> true;
      case "DEPARTMENT" -> base.departmentId() != null && base.departmentId().equals(user.departmentId());
      default -> false;
    };
  }

  /**
   * Checks whether an actor may edit a base and its documents.
   *
   * @param user actor
   * @param base base
   * @return true when writable
   */
  public boolean canWrite(KnowledgeUser user, KnowledgeBase base) {
    return user.admin() || base.ownerId().equals(user.id());
  }
}
