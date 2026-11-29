package com.deepersonal.deepersonal.server.app.system;

import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Unauthenticated liveness endpoint used by local checks and probes. */
@RestController
@RequestMapping("/api/v1/system")
public class SystemController {

  /**
   * Reports that the process is serving requests.
   *
   * @return a stable health body
   */
  @GetMapping("/health")
  public Map<String, String> health() {
    return Map.of("status", "ok");
  }
}
