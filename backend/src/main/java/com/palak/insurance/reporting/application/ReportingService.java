package com.palak.insurance.reporting.application;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

/**
 * Read-only reporting. The one module allowed to read other modules' tables, and only with SELECT:
 * reports are aggregations across the whole business, so plain SQL is the right tool here (no entities).
 *
 * Loss ratio (simplified): claims paid on losses in a month ÷ premium earned in that month,
 * where premium earned = annual premium / 12 for every policy in force during the month.
 */
@Service
public class ReportingService {

    private static final String LOSS_RATIO_BY_MONTH = """
            WITH months AS (
                SELECT generate_series(date_trunc('month', CAST(:from AS date)),
                                       date_trunc('month', CAST(:to AS date)),
                                       interval '1 month')::date AS month_start
            )
            SELECT m.month_start,
                   COALESCE((SELECT SUM(c.approved_amount)
                               FROM claim c
                              WHERE c.status IN ('PAID', 'CLOSED')
                                AND c.approved_amount IS NOT NULL
                                AND c.loss_date >= m.month_start
                                AND c.loss_date <  (m.month_start + interval '1 month')), 0) AS claims_paid,
                   COALESCE((SELECT SUM(p.annual_premium) / 12
                               FROM policy p
                              WHERE p.effective_date < (m.month_start + interval '1 month')
                                AND LEAST(p.expiry_date, COALESCE(p.cancellation_date, p.expiry_date)) > m.month_start
                            ), 0) AS premium_earned
              FROM months m
             ORDER BY m.month_start
            """;

    private final JdbcClient jdbc;
    private final Clock clock;

    public ReportingService(JdbcClient jdbc, Clock clock) {
        this.jdbc = jdbc;
        this.clock = clock;
    }

    public record MonthlyLossRatio(LocalDate month, BigDecimal claimsPaid, BigDecimal premiumEarned,
                                   BigDecimal lossRatioPercent) {
    }

    public record Dashboard(BigDecimal lossRatioPercent,
                            BigDecimal premiumWrittenThisMonth,
                            long openClaims,
                            long claimsAwaitingDecision,
                            BigDecimal quoteToBindPercent) {
    }

    @Transactional(readOnly = true)
    public List<MonthlyLossRatio> lossRatioByMonth(int months) {
        LocalDate to = LocalDate.now(clock).withDayOfMonth(1);
        LocalDate from = to.minusMonths(Math.max(1, months) - 1L);
        return jdbc.sql(LOSS_RATIO_BY_MONTH)
                .param("from", from)
                .param("to", to)
                .query((rs, i) -> {
                    BigDecimal paid = rs.getBigDecimal("claims_paid");
                    BigDecimal earned = rs.getBigDecimal("premium_earned");
                    return new MonthlyLossRatio(rs.getObject("month_start", LocalDate.class),
                            paid.setScale(2, RoundingMode.HALF_UP),
                            earned.setScale(2, RoundingMode.HALF_UP),
                            percent(paid, earned));
                })
                .list();
    }

    @Transactional(readOnly = true)
    public Dashboard dashboard() {
        LocalDate monthStart = LocalDate.now(clock).withDayOfMonth(1);
        LocalDate nextMonth = monthStart.plusMonths(1);

        List<MonthlyLossRatio> current = lossRatioByMonth(1);
        BigDecimal lossRatio = current.isEmpty() ? null : current.getFirst().lossRatioPercent();

        BigDecimal premiumWritten = jdbc.sql("""
                        SELECT COALESCE(SUM(annual_premium), 0) FROM policy
                         WHERE effective_date >= :start AND effective_date < :end
                           AND status IN ('ISSUED', 'CANCELLED', 'EXPIRED')
                        """)
                .param("start", monthStart).param("end", nextMonth)
                .query(BigDecimal.class).single();

        long open = jdbc.sql("SELECT COUNT(*) FROM claim WHERE status IN ('REPORTED', 'APPROVED')")
                .query(Long.class).single();
        long awaiting = jdbc.sql("SELECT COUNT(*) FROM claim WHERE status = 'REPORTED'")
                .query(Long.class).single();

        // of policies created this month that got a price, how many were accepted (bound or later)
        var conversion = jdbc.sql("""
                        SELECT COUNT(*) FILTER (WHERE annual_premium IS NOT NULL) AS quoted,
                               COUNT(*) FILTER (WHERE status IN ('BOUND', 'ISSUED', 'CANCELLED', 'EXPIRED')
                                                  AND annual_premium IS NOT NULL) AS bound
                          FROM policy
                         WHERE created_at >= :start AND created_at < :end
                        """)
                .param("start", monthStart.atStartOfDay(clock.getZone()).toOffsetDateTime())
                .param("end", nextMonth.atStartOfDay(clock.getZone()).toOffsetDateTime())
                .query((rs, i) -> new long[]{rs.getLong("quoted"), rs.getLong("bound")})
                .single();

        BigDecimal quoteToBind = percent(BigDecimal.valueOf(conversion[1]), BigDecimal.valueOf(conversion[0]));
        return new Dashboard(lossRatio, premiumWritten.setScale(2, RoundingMode.HALF_UP), open, awaiting, quoteToBind);
    }

    /** part ÷ whole × 100 to one decimal; null when there is nothing to divide by. */
    static BigDecimal percent(BigDecimal part, BigDecimal whole) {
        if (whole == null || whole.signum() == 0) {
            return null;
        }
        return part.multiply(BigDecimal.valueOf(100)).divide(whole, 1, RoundingMode.HALF_UP);
    }
}
