package pl.romaniec.traveladvance.request;

import io.camunda.client.annotation.JobWorker;
import io.camunda.client.annotation.Variable;
import io.camunda.client.api.response.ActivatedJob;
import io.camunda.client.api.worker.JobClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import pl.romaniec.traveladvance.nbp.ExchangeRateRepository;
import pl.romaniec.traveladvance.nbp.ExchangeRateRepository.CurrencyRate;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.util.Map;
import java.util.Objects;

/**
 * Job workers for "wniosek-zaliczka" process
 */
@Component
public class AdvanceRequestWorkers {

    private static final Logger log = LoggerFactory.getLogger(AdvanceRequestWorkers.class);

    static final String STATUS_PAID = "WYPLACONY";
    static final String STATUS_REJECTED = "ODRZUCONY";

    private final ExchangeRateRepository exchangeRateRepository;
    private final TravelAdvanceRepository advanceRepository;
    private final ManagerHrService managerHrService;

    public AdvanceRequestWorkers(ExchangeRateRepository exchangeRateRepository,
                                 TravelAdvanceRepository advanceRepository,
                                 ManagerHrService managerHrService) {
        this.exchangeRateRepository = exchangeRateRepository;
        this.advanceRepository = advanceRepository;
        this.managerHrService = managerHrService;
    }

    @JobWorker(type = "przelicz-pln")
    public Map<String, Object> convertToPln(@Variable("waluta") String currency,
                                            @Variable("kwota") Double amount) {
        CurrencyRate rate = exchangeRateRepository.current(currency).orElseThrow(() -> new IllegalStateException(
                "Brak aktualnego kursu " + currency + ". Uruchom synchronizację kursów NBP"));
        int unit = rate.unit() == null || rate.unit() < 1 ? 1 : rate.unit();
        BigDecimal amountPln = BigDecimal.valueOf(amount)
                .multiply(rate.rate())
                .divide(BigDecimal.valueOf(unit), 2, RoundingMode.HALF_UP);
        log.info("ConvertToPln: {} {} × {} / {} = {} PLN (table {})",
                amount, currency, rate.rate(), unit, amountPln, rate.tableId());
        return Map.of(
                "kwotaPln", amountPln,
                "kurs", rate.rate(),
                "dataKursu", rate.tableDate().toString(),
                "tabelaKursu", rate.tableId());
    }

    @JobWorker(type = "wyznacz-managera")
    public Map<String, Object> assignManager(@Variable("wnioskujacy") String employee) {
        String manager = managerHrService.managerOf(employee);
        log.info("Manager assigned for {}: {}", employee, manager);
        return Map.of("manager", manager);
    }

    @JobWorker(type = "zapisz-status", fetchAllVariables = true)
    public Map<String, Object> saveStatus(ActivatedJob job) {
        Map<String, Object> variables = job.getVariablesAsMap();
        String status = STATUS_REJECTED.equals(variables.get("decyzja")) ? STATUS_REJECTED : STATUS_PAID;
        advanceRepository.save(job.getProcessInstanceKey(), variables, status);
        log.info("Travel advance saved {} {}", job.getProcessInstanceKey(), status);
        return Map.of("status", status);
    }

    /**
     * Mock notification — log only. autoComplete = false is not necessary in that case, it is only for demo
     */
    @JobWorker(type = "powiadomienie", autoComplete = false, timeout = 60_000)
    public void notify(ActivatedJob job, JobClient client,
                       @Variable("rodzajPowiadomienia") String kind,
                       @Variable("wnioskujacy") String employee,
                       @Variable("manager") String manager,
                       @Variable("cel") String purpose,
                       @Variable("kwotaPln") Double amountPln,
                       @Variable("komentarz") String comment,
                       @Variable("adresat") String recipient,
                       @Variable("tresc") String text) {

        String to;
        String subject;
        switch (Objects.requireNonNullElse(kind, "")) {
            case "PRZYPOMNIENIE" -> {
                to = manager;
                subject = "Wniosek czeka na akceptację: zaliczka " + amountPln + " zł (" + employee + ", " + purpose + ")";
            }
            case STATUS_PAID -> {
                to = employee;
                subject = "Zaliczka wypłacona: " + amountPln + " zł (" + purpose + ")";
            }
            case STATUS_REJECTED -> {
                to = employee;
                subject = "Wniosek o zaliczkę odrzucony (" + purpose + "). Komentarz: " + Objects.requireNonNullElse(comment, "-");
            }
            case "INNY" -> {
                to = recipient;
                subject = text;
            }
            default -> {
                to = employee;
                subject = "Zmiana statusu wniosku: " + kind;
            }
        }

        boolean sent = sendMessageMock(to, subject);

        if (sent) {
            client.newCompleteCommand(job)
                    .variables(Map.of("mailTo", to))
                    .send()
                    .join();
            log.info("Job {} completed", job.getKey());
        } else {
            int retriesLeft = job.getRetries() - 1;
            client.newFailCommand(job)
                    .retries(retriesLeft)
                    .retryBackoff(Duration.ofSeconds(10))
                    .errorMessage("Mail delivery error")
                    .send()
                    .join();
            log.warn("Job {} failed, retries left: {}", job.getKey(), retriesLeft);
        }

    }

    /**
     * Dummy method for sending email mock
     * @param to mail recipient
     * @param subject mail subject
     * @return sending result
     */
    private boolean sendMessageMock(String to, String subject) {
        //mock
        if (to == null || to.isBlank()) {
            log.info("[MAIL mock] message sending error - no recipient - {}", subject);
            return false;
        }
        log.info("[MAIL mock] message sent to: {} - {}", to, subject);
        return true;
    }
}
