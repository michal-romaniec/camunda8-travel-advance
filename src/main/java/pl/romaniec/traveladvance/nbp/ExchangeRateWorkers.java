package pl.romaniec.traveladvance.nbp;

import io.camunda.client.annotation.JobWorker;
import io.camunda.client.annotation.Variable;
import io.camunda.client.api.response.ActivatedJob;
import io.camunda.client.exception.CamundaError;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static pl.romaniec.traveladvance.nbp.ExchangeRateJobTypes.*;
import static pl.romaniec.traveladvance.nbp.ExchangeRateVariables.*;

/**
 * Job workers for "Synchronizacja kursów NBP" process
 */
@Component
public class ExchangeRateWorkers {

    private static final Logger log = LoggerFactory.getLogger(ExchangeRateWorkers.class);
    static final List<String> CURRENCIES = List.of("EUR", "USD");
    /** Process variable with the rate of a given currency. */
    static final Map<String, String> RATE_VARIABLES = Map.of("EUR", RATE_EUR, "USD", RATE_USD);

    private final NbpClient nbp;
    private final ExchangeRateRepository ratesRepository;
    private final String defaultOperator;

    public ExchangeRateWorkers(NbpClient nbp, ExchangeRateRepository ratesRepository,
                               @Value("${traveladvance.operator:demo}") String defaultOperator) {
        this.nbp = nbp;
        this.ratesRepository = ratesRepository;
        this.defaultOperator = defaultOperator;
    }

    @JobWorker(type = GET_RATES)
    public Map<String, Object> getRates(ActivatedJob job) {
        NbpClient.TableA[] tables;
        try {
            tables = nbp.getTablesA();
        } catch (RuntimeException e) {
            String msg = "API NBP: " + e.getMessage();
            if (job.getRetries() > 1) {
                log.warn("{} — retrying in 10 s (left: {})", msg, job.getRetries() - 1);
                throw CamundaError.jobError(msg, null, job.getRetries() - 1, Duration.ofSeconds(10), e);
            }
            log.warn("{} — forwarding to the operator ({})", msg, NBP_ERROR);
            throw CamundaError.bpmnError(NBP_ERROR, msg, Map.of(ERROR_MESSAGE, msg));
        }

        Map<String, Object> result = new HashMap<>();
        for (NbpClient.TableA table : tables) {
            result.put(TABLE_NUMBER, table.no());
            result.put(TABLE_DATE, table.effectiveDate().toString());
            for (String currency : CURRENCIES) {
                NbpClient.Rate rate = table.rates().stream()
                        .filter(r -> currency.equals(r.code()))
                        .findFirst()
                        .orElseThrow(() -> new IllegalStateException("Nie znaleziono waluty " + currency + " w tabeli " + table.no()));
                ratesRepository.merge(currency, table.effectiveDate(), table.no(), rate.mid(), 1);
                result.put(RATE_VARIABLES.get(currency), rate.mid());
                log.info("Rate {} = {} (table {} published {})", currency, rate.mid(), table.no(), table.effectiveDate());
            }
        }
        return result;
    }

    @JobWorker(type = DESIGNATE_OPERATOR)
    public Map<String, Object> designateOperator() {
        return Map.of(OPERATOR, defaultOperator);
    }

    @JobWorker(type = SAVE_RATES)
    public Map<String, Object> saveRates(@Variable(RATE_EUR) Double rateEur,
                                         @Variable(RATE_USD) Double rateUsd,
                                         @Variable(TABLE_DATE) String tableDate,
                                         @Variable(OPERATOR) String operator) {
        if (rateEur == null || rateEur <= 0 || rateUsd == null || rateUsd <= 0) {
            throw new IllegalArgumentException("Nieprawidłowe kursy: EUR=" + rateEur + ", USD=" + rateUsd);
        }
        if (tableDate == null || tableDate.isBlank()) {
            throw new IllegalArgumentException("Brak daty tabeli");
        }
        LocalDate date = LocalDate.parse(tableDate);
        if (date.isAfter(LocalDate.now())) {
            throw new IllegalArgumentException("Nieprawidłowa data tabeli: " + date);
        }
        String tableId = "RECZNY: " + operator;
        if (tableId.length() > 32) {
            tableId = tableId.substring(0, 32);
        }
        ratesRepository.merge("EUR", date, tableId, BigDecimal.valueOf(rateEur), 1);
        ratesRepository.merge("USD", date, tableId, BigDecimal.valueOf(rateUsd), 1);
        log.info("Rates created by {}: EUR={}, USD={} (table dated {})", operator, rateEur, rateUsd, date);
        return Map.of(TABLE_NUMBER, tableId, TABLE_DATE, date.toString());
    }
}
