# CareLane Java service

Spring Boot 3 (Java 17) service that runs beside the Supabase backend.

| Feature | Where |
|---|---|
| Wait-time prediction | `GET /api/predictions/queue` |
| Priority escalation (scheduled job) | `scheduler/PriorityEscalationJob` |
| Analytics + CSV export (admin only) | `GET /api/analytics/summary?days=7`, `GET /api/analytics/export.csv?days=7` |

## Setup
1. Run `sql/migration.sql` in the Supabase SQL Editor.
2. Copy `src/main/resources/application-local.properties.example` to `application-local.properties` and fill it in
   (DB connection string, user, password, and the JWT secret or JWKS url from the Supabase dashboard).
3. `mvn spring-boot:run -Dspring-boot.run.profiles=local`
4. Copy `frontend/javaApi.js` to `carelane/src/lib/` and call it from your React components.

## Security notes
- Every endpoint needs a valid Supabase token; the anon key alone is rejected.
- The hospital ID is looked up from the `profiles` table, never taken from the request.
- Java connects as a privileged DB user, so Row Level Security does not apply here; the hospital filter in each query is what protects the data.
