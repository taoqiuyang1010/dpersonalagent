package com.deepersonal.deepersonal.server.directory.application;

import com.deepersonal.deepersonal.server.directory.domain.DepartmentNode;
import com.deepersonal.deepersonal.server.directory.domain.DepartmentSummary;
import com.deepersonal.deepersonal.server.directory.infrastructure.DepartmentMapper;
import com.deepersonal.deepersonal.server.directory.infrastructure.DepartmentRow;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/** Department tree read and write use cases. */
@Service
public class DepartmentService {

  private static final String ACTIVE = "ACTIVE";
  private static final String DISABLED = "DISABLED";
  private static final String ROOT_CODE = "ROOT";

  private final DepartmentMapper departments;

  /**
   * Creates the service.
   *
   * @param departments department mapper
   */
  public DepartmentService(DepartmentMapper departments) {
    this.departments = departments;
  }

  /**
   * Builds the department tree for one organization.
   *
   * @param orgId organization id
   * @return root nodes; normally exactly one
   */
  public List<DepartmentNode> tree(String orgId) {
    List<DepartmentSummary> rows = departments.findByOrgId(orgId).stream()
        .map(DepartmentService::toSummary)
        .toList();
    Map<String, List<DepartmentSummary>> children = new HashMap<>();
    List<DepartmentSummary> roots = new ArrayList<>();
    for (DepartmentSummary row : rows) {
      if (row.parentId() == null) roots.add(row);
      else children.computeIfAbsent(row.parentId(), key -> new ArrayList<>()).add(row);
    }
    return roots.stream()
        .sorted((a, b) -> Integer.compare(a.sortOrder(), b.sortOrder()))
        .map(root -> toNode(root, children))
        .toList();
  }

  /**
   * Creates a department or the root department.
   *
   * @param orgId organization id
   * @param name display name
   * @param parentId parent id, or null for the first root
   * @param code optional code
   * @param sortOrder sibling order
   * @param status active state
   * @return created department
   */
  @Transactional
  public DepartmentSummary create(
      String orgId,
      String name,
      String parentId,
      String code,
      int sortOrder,
      String status) {
    String normalizedName = requireName(name);
    String normalizedStatus = requireStatus(status);
    String normalizedCode = normalizeCode(code);
    if (parentId == null) {
      boolean hasRoot = departments.findByOrgId(orgId).stream().anyMatch(row -> row.getParentId() == null);
      if (hasRoot) throw conflict("根部门已存在，不能重复创建");
    } else {
      requireDepartment(orgId, parentId);
    }
    if (departments.countSiblingName(orgId, parentId, normalizedName, null) > 0) {
      throw conflict("同一上级下已存在同名部门");
    }
    if (normalizedCode != null && departments.countCode(orgId, normalizedCode, null) > 0) {
      throw conflict("部门编码已存在");
    }
    String id = UUID.randomUUID().toString();
    departments.insert(id, orgId, parentId, normalizedName, normalizedCode, sortOrder, normalizedStatus, Instant.now());
    return toSummary(departments.findById(orgId, id));
  }

  /**
   * Updates a department. The root may be renamed but never moved.
   *
   * @param orgId organization id
   * @param id department id
   * @param name display name
   * @param parentId parent id, or null for root
   * @param code optional code
   * @param sortOrder sibling order
   * @param status active state
   * @return updated department
   */
  @Transactional
  public DepartmentSummary update(
      String orgId,
      String id,
      String name,
      String parentId,
      String code,
      int sortOrder,
      String status) {
    DepartmentRow current = requireDepartment(orgId, id);
    String normalizedName = requireName(name);
    String normalizedStatus = requireStatus(status);
    String normalizedCode = normalizeCode(code);
    boolean root = current.getParentId() == null;
    if (root && parentId != null) throw conflict("根部门不能移动到其他部门下");
    if (!root) {
      if (parentId == null) throw conflict("非根部门必须有上级部门");
      if (parentId.equals(id)) throw conflict("部门不能作为自己的上级");
      requireDepartment(orgId, parentId);
      if (isDescendant(orgId, parentId, id)) throw conflict("不能把部门移动到自己的下级");
    }
    if (departments.countSiblingName(orgId, parentId, normalizedName, id) > 0) {
      throw conflict("同一上级下已存在同名部门");
    }
    if (normalizedCode != null && departments.countCode(orgId, normalizedCode, id) > 0) {
      throw conflict("部门编码已存在");
    }
    departments.update(orgId, id, parentId, normalizedName, normalizedCode, sortOrder, normalizedStatus, Instant.now());
    return toSummary(departments.findById(orgId, id));
  }

  /**
   * Deletes an empty, non-root department.
   *
   * @param orgId organization id
   * @param id department id
   */
  @Transactional
  public void delete(String orgId, String id) {
    DepartmentRow current = requireDepartment(orgId, id);
    if (current.getParentId() == null) throw conflict("根部门不能删除");
    long children = departments.countChildren(orgId, id);
    if (children > 0) throw conflict("请先删除或移动该部门下的 " + children + " 个子部门");
    long members = departments.countMembers(id);
    if (members > 0) throw conflict("请先移动该部门下的 " + members + " 名成员");
    departments.delete(orgId, id);
  }

  private boolean isDescendant(String orgId, String candidateParent, String id) {
    String current = candidateParent;
    while (current != null) {
      if (current.equals(id)) return true;
      DepartmentRow row = departments.findById(orgId, current);
      if (row == null) return false;
      current = row.getParentId();
    }
    return false;
  }

  private DepartmentRow requireDepartment(String orgId, String id) {
    DepartmentRow row = departments.findById(orgId, id);
    if (row == null) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "部门不存在");
    }
    return row;
  }

  private static String requireName(String name) {
    String normalized = name == null ? "" : name.trim();
    if (normalized.length() < 2 || normalized.length() > 100) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "部门名称需要 2-100 个字符");
    }
    return normalized;
  }

  private static String requireStatus(String status) {
    String normalized = status == null ? ACTIVE : status.trim().toUpperCase();
    if (!ACTIVE.equals(normalized) && !DISABLED.equals(normalized)) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "部门状态必须是 ACTIVE 或 DISABLED");
    }
    return normalized;
  }

  private static String normalizeCode(String code) {
    if (code == null || code.isBlank()) return null;
    String normalized = code.trim().toUpperCase();
    if (!normalized.matches("[A-Z0-9_-]{2,50}")) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "部门编码仅支持 2-50 位字母、数字、下划线或短横线");
    }
    if (ROOT_CODE.equals(normalized)) return normalized;
    return normalized;
  }

  private static ResponseStatusException conflict(String message) {
    return new ResponseStatusException(HttpStatus.CONFLICT, message);
  }

  private static DepartmentSummary toSummary(DepartmentRow row) {
    return new DepartmentSummary(
        row.getId(),
        row.getParentId(),
        row.getName(),
        row.getCode(),
        row.getSortOrder() == null ? 100 : row.getSortOrder(),
        row.getStatus(),
        row.getMemberCount() == null ? 0 : row.getMemberCount());
  }

  private static DepartmentNode toNode(DepartmentSummary row, Map<String, List<DepartmentSummary>> children) {
    List<DepartmentNode> nodes = children.getOrDefault(row.id(), List.of()).stream()
        .sorted((a, b) -> a.sortOrder() != b.sortOrder()
            ? Integer.compare(a.sortOrder(), b.sortOrder())
            : a.name().compareTo(b.name()))
        .map(child -> toNode(child, children))
        .toList();
    long totalMembers = row.memberCount() + nodes.stream().mapToLong(DepartmentNode::memberCount).sum();
    return new DepartmentNode(row.id(), row.parentId(), row.name(), row.code(), row.sortOrder(), row.status(),
        totalMembers, nodes);
  }
}
