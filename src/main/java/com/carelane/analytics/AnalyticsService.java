package com.carelane.analytics;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/** Feature 5: aggregate reports for admins. */
@Service
public class AnalyticsService {
    public record DoctorStat(String doctor, long visits, double avgConsultMinutes) {}
    public record HourStat(int hour, long visits) {}
    public record Summary(int days, long totalVisits, double avgWaitMinutes, double avgConsultMinutes,
                          Map<String, Long> byPriority, List<DoctorStat> perDoctor, List<HourStat> peakHours) {}

    private final JdbcTemplate jdbc;
    private final String timezone;

    public AnalyticsService(JdbcTemplate jdbc, @Value("${carelane.timezone}") String timezone) {
        this.jdbc = jdbc;
        this.timezone = timezone;
    }

    public Summary summary(UUID hospitalId, int days) {
        Map<String, Object> t = jdbc.queryForMap("""
            select count(*) as total,
                   coalesce(round(avg(extract(epoch from (started_at - arrived_at)) / 60.0)::numeric, 1), 0) as avg_wait,
                   coalesce(round(avg(extract(epoch from (completed_at - started_at)) / 60.0)::numeric, 1), 0) as avg_consult
            from visits
            where hospital_id = ? and arrived_at >= now() - (? * interval '1 day')
            """, hospitalId, days);

        Map<String, Long> byPriority = new LinkedHashMap<>();
        jdbc.query("""
            select priority::text as p, count(*) as n from visits
            where hospital_id = ? and arrived_at >= now() - (? * interval '1 day')
            group by priority order by min(case priority when 'critical' then 0 when 'urgent' then 1 else 2 end)
            """, rs -> { byPriority.put(rs.getString("p"), rs.getLong("n")); }, hospitalId, days);

        List<DoctorStat> perDoctor = jdbc.query("""
            select d.name, count(*) as n,
                   coalesce(round(avg(extract(epoch from (v.completed_at - v.started_at)) / 60.0)::numeric, 1), 0) as avg_consult
            from visits v join doctors d on d.id = v.doctor_id
            where v.hospital_id = ? and v.arrived_at >= now() - (? * interval '1 day')
            group by d.id, d.name order by n desc
            """, (rs, i) -> new DoctorStat(rs.getString("name"), rs.getLong("n"), rs.getDouble("avg_consult")),
            hospitalId, days);

        List<HourStat> peakHours = jdbc.query("""
            select extract(hour from (arrived_at at time zone ?))::int as hr, count(*) as n
            from visits
            where hospital_id = ? and arrived_at >= now() - (? * interval '1 day')
            group by hr order by hr
            """, (rs, i) -> new HourStat(rs.getInt("hr"), rs.getLong("n")),
            timezone, hospitalId, days);

        return new Summary(days, ((Number) t.get("total")).longValue(),
                ((BigDecimal) t.get("avg_wait")).doubleValue(),
                ((BigDecimal) t.get("avg_consult")).doubleValue(),
                byPriority, perDoctor, peakHours);
    }

    /** CSV of visits. Patient names are left out on purpose: reports don't need personal data. */
    public String csv(UUID hospitalId, int days) {
        StringBuilder sb = new StringBuilder(
            "visit_id,priority,status,doctor,arrived_at,started_at,completed_at,wait_minutes,consult_minutes\n");
        jdbc.query("""
            select v.id, v.priority::text as priority, v.status::text as status, d.name as doctor,
                   v.arrived_at, v.started_at, v.completed_at,
                   round((extract(epoch from (v.started_at - v.arrived_at)) / 60.0)::numeric, 1) as wait_min,
                   round((extract(epoch from (v.completed_at - v.started_at)) / 60.0)::numeric, 1) as consult_min
            from visits v left join doctors d on d.id = v.doctor_id
            where v.hospital_id = ? and v.arrived_at >= now() - (? * interval '1 day')
            order by v.arrived_at
            """, rs -> {
                sb.append(esc(rs.getString("id"))).append(',')
                  .append(esc(rs.getString("priority"))).append(',')
                  .append(esc(rs.getString("status"))).append(',')
                  .append(esc(rs.getString("doctor"))).append(',')
                  .append(esc(rs.getString("arrived_at"))).append(',')
                  .append(esc(rs.getString("started_at"))).append(',')
                  .append(esc(rs.getString("completed_at"))).append(',')
                  .append(esc(rs.getString("wait_min"))).append(',')
                  .append(esc(rs.getString("consult_min"))).append('\n');
            }, hospitalId, days);
        return sb.toString();
    }

    private static String esc(String v) {
        if (v == null) return "";
        String s = v.replace("\"", "\"\"");
        return (s.contains(",") || s.contains("\"") || s.contains("\n")) ? "\"" + s + "\"" : s;
    }
}
