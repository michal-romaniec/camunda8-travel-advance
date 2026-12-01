package pl.romaniec.traveladvance.request;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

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
                text(v.get("wnioskujacy")),
                text(v.get("typDelegacji")),
                text(v.get("cel")),
                number(v.get("kwota")),
                v.get("waluta") == null ? "PLN" : text(v.get("waluta")),   // domestic trip: currency field is hidden
                number(v.get("kwotaPln")),
                number(v.get("kurs")),
                v.get("wymaganaAkceptacja") instanceof Boolean b ? b : null,
                text(v.get("manager")),
                text(v.get("decyzja")),
                text(v.get("komentarz")),
                text(v.get("dataPrzelewu")),   // "2026-12-01" from the form; H2 casts it to DATE
                number(v.get("kwotaWyplacona")),
                text(v.get("walutaWyplaty")),
                text(v.get("rachunek")),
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
