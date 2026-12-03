package pl.romaniec.traveladvance.request;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static pl.romaniec.traveladvance.request.AdvanceRequestVariables.*;

/**
 * Business data of a travel advance request
 * Process state is stored by Camunda internally
 */
@Repository
public class TravelAdvanceRepository {

    private final JdbcTemplate jdbc;

    public TravelAdvanceRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void save(long processInstanceKey, Map<String, Object> v, String status) {
        jdbc.update("""
                        MERGE INTO travel_advance (process_instance_key, requester, trip_type, purpose, amount, currency,
                            amount_pln, exchange_rate, approval_required, manager, decision, decision_comment,
                            payment_date, paid_amount, payment_currency, bank_account, status, updated_at)
                        KEY (process_instance_key)
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, CURRENT_TIMESTAMP)
                        """,
                processInstanceKey,
                text(v.get(EMPLOYEE)),
                text(v.get(TRIP_TYPE)),
                text(v.get(PURPOSE)),
                number(v.get(AMOUNT)),
                v.get(CURRENCY) == null ? "PLN" : text(v.get(CURRENCY)),   // domestic trip: currency field is hidden
                number(v.get(AMOUNT_PLN)),
                number(v.get(RATE)),
                v.get(APPROVAL_REQUIRED) instanceof Boolean b ? b : null,
                text(v.get(MANAGER)),
                text(v.get(DECISION)),
                text(v.get(COMMENT)),
                text(v.get(PAYMENT_DATE)),   // "2026-12-01" from the form; H2 casts it to DATE
                number(v.get(PAID_AMOUNT)),
                text(v.get(PAYMENT_CURRENCY)),
                text(v.get(BANK_ACCOUNT)),
                status);
    }

    public List<Map<String, Object>> findAll() {
        return jdbc.queryForList("SELECT * FROM travel_advance ORDER BY updated_at DESC");
    }

    private static String text(Object o) {
        return o == null || o.toString().isBlank() ? null : o.toString();
    }

    private static BigDecimal number(Object o) {
        return o instanceof Number n ? new BigDecimal(n.toString()) : null;
    }
}
