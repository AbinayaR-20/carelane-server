package com.carelane.security;

import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.ResultSetExtractor;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

/**
 * Java connects to Postgres as a privileged user, which bypasses Row Level Security.
 * So we look up the caller's hospital ourselves and pass it into every query.
 */
@Component
public class CurrentUserResolver {
    private final JdbcTemplate jdbc;

    public CurrentUserResolver(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public CurrentUser from(Jwt jwt) {
        // The public anon key is also a valid JWT, but it is not a signed-in user.
        if (!"authenticated".equals(jwt.getClaimAsString("role")) || jwt.getSubject() == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Not a signed-in user");
        }
        UUID userId = UUID.fromString(jwt.getSubject());
        return jdbc.query(
            "select hospital_id, role::text as role from profiles where id = ?",
            (ResultSetExtractor<CurrentUser>) rs -> {
                if (!rs.next() || rs.getObject("hospital_id") == null) {
                    throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Account is not linked to a hospital");
                }
                return new CurrentUser(userId, rs.getObject("hospital_id", UUID.class), rs.getString("role"));
            },
            userId);
    }
}
