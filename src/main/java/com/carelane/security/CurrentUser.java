package com.carelane.security;

import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** Who is calling, and which hospital they belong to (read from the DB, never from the client). */
public record CurrentUser(UUID id, UUID hospitalId, String role) {
    public void requireRole(String required) {
        if (!required.equals(role)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Requires role: " + required);
        }
    }
}
