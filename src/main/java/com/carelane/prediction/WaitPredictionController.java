package com.carelane.prediction;

import java.util.List;
import com.carelane.security.CurrentUserResolver;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/predictions")
public class WaitPredictionController {
    private final WaitPredictionService service;
    private final CurrentUserResolver users;

    public WaitPredictionController(WaitPredictionService service, CurrentUserResolver users) {
        this.service = service;
        this.users = users;
    }

    /** GET /api/predictions/queue  ->  one estimate per waiting visit in the caller's hospital. */
    @GetMapping("/queue")
    public List<WaitEstimate> queue(@AuthenticationPrincipal Jwt jwt) {
        return service.forHospital(users.from(jwt).hospitalId());
    }
}
