package io.github.harshveerthind.spotifystats.controller;

import io.github.harshveerthind.spotifystats.service.StatsService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class ExportController {

    private static final MediaType TEXT_CSV = MediaType.parseMediaType("text/csv; charset=utf-8");

    private final StatsService statsService;

    public ExportController(StatsService statsService) {
        this.statsService = statsService;
    }

    @GetMapping("/api/export/last30.csv")
    public ResponseEntity<String> exportLast30(Authentication authentication) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=last30.csv")
                .contentType(TEXT_CSV)
                .body(statsService.exportLast30Csv(authentication.getName()));
    }
}
