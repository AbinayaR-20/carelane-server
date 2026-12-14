package com.carelane.scheduler;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Feature 2: nobody waits forever.
 * Every minute, bump waiting patients up one level once they have spent too long at their current level:
 *   standard -> urgent  after 45 min,  urgent -> critical  after 90 min (both configurable).
 * escalated_at remembers the last bump so a patient climbs one step at a time.
 * The update is one atomic SQL statement, and the React app's realtime subscription shows the change.
 */
@Component
public class PriorityEscalationJob {
    private static final Logger log = LoggerFactory.getLogger(PriorityEscalationJob.class);

    private final JdbcTemplate jdbc;
    private final int standardToUrgent;
    private final int urgentToCritical;

    public PriorityEscalationJob(JdbcTemplate jdbc,
            @Value("${carelane.escalation.standard-to-urgent-minutes}") int standardToUrgent,
            @Value("${carelane.escalation.urgent-to-critical-minutes}") int urgentToCritical) {
        this.jdbc = jdbc;
        this.standardToUrgent = standardToUrgent;
        this.urgentToCritical = urgentToCritical;
    }

    @Scheduled(fixedDelayString = "${carelane.escalation.interval-ms}")
    public void escalate() {
        // Do the higher level first so one run never moves the same patient two steps.
        int toCritical = bump("urgent", "critical", urgentToCritical);
        int toUrgent = bump("standard", "urgent", standardToUrgent);
        if (toCritical + toUrgent > 0) {
            log.info("Escalated {} visit(s) to critical and {} to urgent", toCritical, toUrgent);
        }
    }

    private int bump(String from, String to, int minutes) {
        return jdbc.update("""
            update visits
               set priority = ?::priority_t, escalated_at = now()
             where status = 'waiting'
               and priority = ?::priority_t
               and coalesce(escalated_at, arrived_at) < now() - (? * interval '1 minute')
            """, to, from, minutes);
    }
}
