package pl.romaniec.traveladvance.nbp;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Repository
public class ExchangeRateRepository {

    private final JdbcTemplate jdbc;

    public ExchangeRateRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void merge(String currency, LocalDate tableDate, String tableId, BigDecimal rate, Integer unit) {
        jdbc.update("""
                MERGE INTO currency_rate (currency, table_date, table_id, rate, unit, created_at)
                KEY (currency, table_date)
                VALUES (?, ?, ?, ?, ?, CURRENT_TIMESTAMP)
                """, currency, tableDate, tableId, rate, unit);
    }

    public Optional<CurrencyRate> current(String currency) {
        return jdbc.query("""
                        SELECT currency, table_date, table_id, rate, unit
                        FROM currency_rate WHERE currency = ?
                                         and table_date < ?
                        ORDER BY table_date DESC LIMIT 1
                        """,
                (rs, i) -> new CurrencyRate(
                        rs.getString("currency"),
                        rs.getDate("table_date").toLocalDate(),
                        rs.getString("table_id"),
                        rs.getBigDecimal("rate"),
                        rs.getInt("unit")),
                currency, LocalDate.now()).stream().findFirst();
    }

    public record CurrencyRate(String currency, LocalDate tableDate, String tableId, BigDecimal rate, Integer unit) {

    }
}
