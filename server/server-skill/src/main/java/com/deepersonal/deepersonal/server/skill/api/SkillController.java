package com.deepersonal.deepersonal.server.skill.api;

import com.deepersonal.deepersonal.server.skill.application.SkillDto;
import com.deepersonal.deepersonal.server.skill.application.SkillService;
import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/** Signed-in user and administrator SKILL management endpoints. */
@RestController
@RequestMapping("/api/v1/skills")
public class SkillController {
  private final SkillService skills;

  public SkillController(SkillService skills) {
    this.skills = skills;
  }

  /** Lists SKILLs visible to the caller. */
  @GetMapping
  public List<SkillDto.Summary> list(@AuthenticationPrincipal Jwt jwt,
      @RequestParam(required = false) String scope) {
    String orgId = org(jwt);
    String userId = jwt.getSubject();
    boolean admin = admin(jwt);
    if ("all".equals(scope) && admin) return skills.all(orgId, null, userId, true);
    if ("mine".equals(scope)) return skills.mine(orgId, userId, admin);
    return skills.available(orgId, userId, admin);
  }

  /** Imports a ZIP or SKILL.md as a private or public SKILL. */
  @PostMapping("/import")
  public SkillDto.Summary importSkill(@RequestPart("file") MultipartFile file,
      @RequestParam(defaultValue = "PRIVATE") String visibility,
      @AuthenticationPrincipal Jwt jwt) {
    return skills.importSkill(org(jwt), jwt.getSubject(), file, visibility);
  }

  /** Returns one SKILL with body, versions, and resources. */
  @GetMapping("/{id}")
  public SkillDto.Detail detail(@PathVariable String id, @AuthenticationPrincipal Jwt jwt) {
    return skills.detail(id, jwt.getSubject(), admin(jwt));
  }

  /** Creates a private or public SKILL. */
  @PostMapping
  public SkillDto.Summary create(@RequestBody SkillDto.SaveRequest request, @AuthenticationPrincipal Jwt jwt) {
    return skills.create(org(jwt), jwt.getSubject(), request);
  }

  /** Saves a new version of an owned SKILL. */
  @PutMapping("/{id}")
  public SkillDto.Summary update(@PathVariable String id, @RequestBody SkillDto.SaveRequest request,
      @AuthenticationPrincipal Jwt jwt) {
    return skills.update(id, jwt.getSubject(), admin(jwt), request);
  }

  /** Disables an owned SKILL; it no longer appears in the runtime catalog. */
  @DeleteMapping("/{id}")
  public void disable(@PathVariable String id, @AuthenticationPrincipal Jwt jwt) {
    skills.disable(id, jwt.getSubject(), admin(jwt));
  }

  /** Deletes an owned SKILL; creator or administrator only. */
  @DeleteMapping("/{id}/permanent")
  public void remove(@PathVariable String id, @AuthenticationPrincipal Jwt jwt) {
    skills.remove(id, jwt.getSubject(), admin(jwt));
  }

  /** Uploads one resource to the current editing version. */
  @PostMapping("/{id}/resources")
  public SkillDto.ResourceView upload(@PathVariable String id, @RequestPart("file") MultipartFile file,
      @AuthenticationPrincipal Jwt jwt) {
    return skills.uploadResource(id, jwt.getSubject(), admin(jwt), file);
  }

  /** Deletes one resource. */
  @DeleteMapping("/{id}/resources/{resourceId}")
  public void deleteResource(@PathVariable String id, @PathVariable String resourceId,
      @AuthenticationPrincipal Jwt jwt) {
    skills.deleteResource(id, resourceId, jwt.getSubject(), admin(jwt));
  }

  /** Approves or rejects a pending public SKILL. */
  @PostMapping("/{id}/review")
  public SkillDto.Summary review(@PathVariable String id, @RequestBody SkillDto.ReviewRequest request,
      @AuthenticationPrincipal Jwt jwt) {
    if (!admin(jwt)) throw new org.springframework.web.server.ResponseStatusException(
        org.springframework.http.HttpStatus.FORBIDDEN, "只有管理员可以审核公开 SKILL");
    return skills.review(id, jwt.getSubject(), request);
  }

  /** Materializes available SKILLs for the desktop skill provider. */
  @GetMapping("/sync")
  public List<SkillDto.SyncSkill> sync(@AuthenticationPrincipal Jwt jwt) {
    return skills.sync(org(jwt), jwt.getSubject());
  }

  private static String org(Jwt jwt) {
    String orgId = jwt.getClaimAsString("org_id");
    if (orgId == null || orgId.isBlank()) {
      throw new org.springframework.web.server.ResponseStatusException(
          org.springframework.http.HttpStatus.BAD_REQUEST, "缺少组织信息");
    }
    return orgId;
  }

  private static boolean admin(Jwt jwt) {
    Object roles = jwt.getClaims().get("roles");
    return roles instanceof java.util.Collection<?> values && values.contains("ADMIN");
  }
}
