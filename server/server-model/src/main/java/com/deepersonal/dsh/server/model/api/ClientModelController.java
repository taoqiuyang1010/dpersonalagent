package com.deepersonal.deepersonal.server.model.api;

import com.deepersonal.deepersonal.server.model.application.ModelAdminService;
import com.deepersonal.deepersonal.server.model.domain.ClientModel;
import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Client model catalog endpoint. */
@RestController
@RequestMapping("/api/v1/client")
public class ClientModelController {

  private final ModelAdminService modelAdminService;

  /**
   * Creates the controller.
   *
   * @param modelAdminService model service
   */
  public ClientModelController(ModelAdminService modelAdminService) {
    this.modelAdminService = modelAdminService;
  }

  /**
   * Lists enabled models for the authenticated user's organization.
   *
   * @param jwt authenticated client token
   * @return enabled models with provider names
   */
  @GetMapping("/models")
  public List<ClientModel> models(@AuthenticationPrincipal Jwt jwt) {
    return modelAdminService.listClientModels(
        jwt.getClaimAsString("org_id"),
        jwt.getSubject(),
        jwt.getClaimAsStringList("roles"));
  }
}
