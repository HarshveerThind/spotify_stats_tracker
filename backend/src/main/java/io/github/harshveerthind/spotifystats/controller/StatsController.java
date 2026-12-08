package io.github.harshveerthind.spotifystats.controller;

import io.github.harshveerthind.spotifystats.dto.DayStatsResponse;
import io.github.harshveerthind.spotifystats.dto.HeatmapDayDto;
import io.github.harshveerthind.spotifystats.dto.ItemsResponse;
import io.github.harshveerthind.spotifystats.dto.MostSkippedResponse;
import io.github.harshveerthind.spotifystats.dto.RecentPlayDto;
import io.github.harshveerthind.spotifystats.dto.SummaryResponse;
import io.github.harshveerthind.spotifystats.service.StatsService;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Every endpoint here needs a logged-in session; Spring Security returns 401 otherwise. */
@RestController
@RequestMapping("/api")
public class StatsController {

    private final StatsService statsService;

    public StatsController(StatsService statsService) {
        this.statsService = statsService;
    }

    @GetMapping("/recent")
    public ItemsResponse<RecentPlayDto> recent(Authentication authentication) {
        return new ItemsResponse<>(statsService.recent(authentication.getName()));
    }

    @GetMapping("/summary/last30")
    public SummaryResponse summaryLast30(Authentication authentication) {
        return statsService.summaryLast30(authentication.getName());
    }

    @GetMapping("/summary")
    public SummaryResponse summary(Authentication authentication,
                                      @RequestParam(defaultValue = "30d") String window) {
        return statsService.summary(authentication.getName(), window);
    }

    /** start and end are optional YYYY-MM-DD dates (UTC), both inclusive. */
    @GetMapping("/heatmap")
    public ItemsResponse<HeatmapDayDto> heatmap(Authentication authentication,
                                                @RequestParam(name = "start", required = false) String start,
                                                @RequestParam(name = "end", required = false) String end) {
        return new ItemsResponse<>(statsService.heatmap(authentication.getName(), start, end));
    }

    @GetMapping("/most-skipped")
    public MostSkippedResponse mostSkipped(Authentication authentication,
                                           @RequestParam(name = "window", defaultValue = "30d") String window) {
        return statsService.mostSkipped(authentication.getName(), window);
    }

    /**
     * One day of captured listening. date is YYYY-MM-DD (defaults to today) and tz is an
     * IANA zone such as Europe/London (defaults to UTC) that sets the day's boundaries.
     */
    @GetMapping("/day")
    public DayStatsResponse day(Authentication authentication,
                                @RequestParam(name = "date", required = false) String date,
                                @RequestParam(name = "tz", defaultValue = "UTC") String tz) {
        return statsService.day(authentication.getName(), date, tz);
    }
}
