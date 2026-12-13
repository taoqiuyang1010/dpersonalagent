package com.deepersonal.deepersonal.server.gateway.api;

import com.deepersonal.deepersonal.server.gateway.application.ChatGatewayService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import tools.jackson.databind.JsonNode;

/** OpenAI-compatible streaming chat endpoint. */
@RestController
public class ChatGatewayController {

  private final ChatGatewayService gatewayService;

  /**
   * Creates the controller.
   *
   * @param gatewayService gateway service
   */
  public ChatGatewayController(ChatGatewayService gatewayService) {
    this.gatewayService = gatewayService;
  }

  /**
   * Streams one chat completion.
   *
   * @param body OpenAI-compatible request body
   * @param knowledgeRetrieval optional {@code X-Knowledge-Retrieval} header; {@code off} answers without retrieval
   * @param jwt authenticated client token
   * @return SSE emitter
   */
  @PostMapping("/v1/chat/completions")
  public SseEmitter completions(
      @RequestBody JsonNode body,
      @RequestHeader(value = "X-Knowledge-Retrieval", required = false) String knowledgeRetrieval,
      @AuthenticationPrincipal Jwt jwt) {
    return gatewayService.stream(body, knowledgeRetrieval, jwt);
  }
}
