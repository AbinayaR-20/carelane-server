package com.carelane.prediction;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/**
 * Feature 1: wait-time prediction.
 *
 * Simple model (easy to explain in an interview):
 *   avg consult time  = average of the hospital's last 50 finished visits (default 15 min)
 *   capacity          = doctors on duty
 *   free doctors      = capacity - consultations in progress
 *   patients ahead < free doctors  -> no wait
 *   otherwise                      -> number of "rounds" of consultations to wait x avg consult time
 */
@Service
public class WaitPredictionService {
    private static final double DEFAULT_CONSULT_MINUTES = 15;

    private final JdbcTemplate jdbc;

    public WaitPredictionService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<WaitEstimate> forHospital(UUID hospitalId) {
        double avg = avgConsultMinutes(hospitalId);
        int capacity = Math.max(doctorsOnDuty(hospitalId), 1);
        int busy = count("select count(*) from visits where hospital_id = ? and status = 'in_consult'", hospitalId);
        int free = Math.max(capacity - busy, 0);

        // Same order the UI uses: critical, then urgent, then standard; earliest arrival first.
        List<WaitEstimate> out = new ArrayList<>();
        List<Object[]> queue = jdbc.query("""
            select id, priority::text as priority from visits
            where hospital_id = ? and status = 'waiting'
            order by case priority when 'critical' then 0 when 'urgent' then 1 else 2 end, arrived_at
            """, (rs, i) -> new Object[] { rs.getObject("id", UUID.class), rs.getString("priority") }, hospitalId);

        for (int i = 0; i < queue.size(); i++) {
            int wait = i < free ? 0 : (int) Math.ceil(avg * Math.ceil((i - free + 1.0) / capacity));
            out.add(new WaitEstimate((UUID) queue.get(i)[0], (String) queue.get(i)[1], i + 1, wait));
        }
        return out;
    }

    private double avgConsultMinutes(UUID hospitalId) {
        Double avg = jdbc.queryForObject("""
            select avg(extract(epoch from (completed_at - started_at)) / 60.0)
            from (select started_at, completed_at from visits
                  where hospital_id = ? and status = 'done'
                    and started_at is not null and completed_at is not null
                  order by completed_at desc limit 50) recent
            """, Double.class, hospitalId);
        return (avg == null || avg < 1) ? DEFAULT_CONSULT_MINUTES : avg;
    }

    /** A doctor counts as "on duty" if marked available, or currently seeing a patient. */
    private int doctorsOnDuty(UUID hospitalId) {
        return count("""
            select count(*) from doctors d
            where d.hospital_id = ?
              and (d.available or exists (select 1 from visits v where v.doctor_id = d.id and v.status = 'in_consult'))
            """, hospitalId);
    }

    private int count(String sql, UUID hospitalId) {
        Integer n = jdbc.queryForObject(sql, Integer.class, hospitalId);
        return n == null ? 0 : n;
    }
}
