package io.github.harshveerthind.spotifystats.controller;

import io.github.harshveerthind.spotifystats.dto.HealthResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class HealthController {

    @GetMapping("/api/health")
    public HealthResponse index() {
        return new HealthResponse(true, "Backend up");
    }
}
