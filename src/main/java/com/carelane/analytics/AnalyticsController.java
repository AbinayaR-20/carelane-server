package com.carelane.analytics;

import com.carelane.security.CurrentUser;
import com.carelane.security.CurrentUserResolver;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/analytics")
public class AnalyticsController {
    private final AnalyticsService service;
    private final CurrentUserResolver users;

    public AnalyticsController(AnalyticsService service, CurrentUserResolver users) {
        this.service = service;
        this.users = users;
    }

    @GetMapping("/summary")
    public AnalyticsService.Summary summary(@AuthenticationPrincipal Jwt jwt,
                                            @RequestParam(defaultValue = "7") int days) {
        CurrentUser u = users.from(jwt);
        u.requireRole("admin");
        return service.summary(u.hospitalId(), clamp(days));
    }

    @GetMapping("/export.csv")
    public ResponseEntity<String> export(@AuthenticationPrincipal Jwt jwt,
                                         @RequestParam(defaultValue = "7") int days) {
        CurrentUser u = users.from(jwt);
        u.requireRole("admin");
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=carelane-visits.csv")
                .contentType(new MediaType("text", "csv"))
                .body(service.csv(u.hospitalId(), clamp(days)));
    }

    private static int clamp(int days) {
        return Math.min(Math.max(days, 1), 90);
    }
}
