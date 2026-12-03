package pl.romaniec.traveladvance.request;

import io.camunda.client.annotation.JobWorker;
import io.camunda.client.annotation.Variable;
import io.camunda.client.annotation.VariablesAsType;
import io.camunda.client.api.response.ActivatedJob;
import io.camunda.client.api.worker.JobClient;
import io.camunda.client.exception.CamundaError;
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
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import static pl.romaniec.traveladvance.request.AdvanceRequestJobTypes.*;
import static pl.romaniec.traveladvance.request.AdvanceRequestVariables.*;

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

    @JobWorker(type = CONVERT_TO_PLN)
    public Map<String, Object> convertToPln(@Variable(CURRENCY) String currency,
                                            @Variable(AMOUNT) Double amount) {
        CurrencyRate rate = exchangeRateRepository.current(currency).orElseThrow(() -> new IllegalStateException(
                "Brak aktualnego kursu " + currency + ". Uruchom synchronizację kursów NBP"));
        int unit = rate.unit() == null || rate.unit() < 1 ? 1 : rate.unit();
        BigDecimal amountPln = BigDecimal.valueOf(amount)
                .multiply(rate.rate())
                .divide(BigDecimal.valueOf(unit), 2, RoundingMode.HALF_UP);
        log.info("ConvertToPln: {} {} × {} / {} = {} PLN (table {})",
                amount, currency, rate.rate(), unit, amountPln, rate.tableId());
        return Map.of(
                AMOUNT_PLN, amountPln,
                RATE, rate.rate(),
                RATE_DATE, rate.tableDate().toString(),
                RATE_TABLE, rate.tableId());
    }

    @JobWorker(type = ASSIGN_MANAGER)
    public Map<String, Object> assignManager(@Variable(EMPLOYEE) String employee) {
        String manager = managerHrService.managerOf(employee);
        log.info("Manager assigned for {}: {}", employee, manager);
        return Map.of(MANAGER, manager);
    }

    @JobWorker(type = SAVE_STATUS, fetchAllVariables = true)
    public Map<String, Object> saveStatus(ActivatedJob job) {
        Map<String, Object> variables = job.getVariablesAsMap();
        String status = STATUS_REJECTED.equals(variables.get(DECISION)) ? STATUS_REJECTED : STATUS_PAID;
        advanceRepository.save(job.getProcessInstanceKey(), variables, status);
        log.info("Travel advance saved {} {}", job.getProcessInstanceKey(), status);
        return Map.of(STATUS, status);
    }

    /**
     * Mock notification — log only. autoComplete = false is not necessary in that case, it is only for demo
     * (ActivatedJob disables variable detection, all variables are fetched by default; fetchAllVariables = true is only for readability)
     */
    @JobWorker(type = NOTIFY, autoComplete = false, timeout = 60_000, fetchAllVariables = true)
    public void notify(ActivatedJob job, JobClient client, @VariablesAsType NotificationVariables v) {
        NotificationKind kind;
        try {
            kind = NotificationKind.fromBpmn(v.kind());
        } catch (IllegalArgumentException iae) {
            throw CamundaError.jobError(iae.getMessage(), null, 0, null, iae);
        }
        record Mail(String to, String subject) {}

        Mail mail = switch (kind) {
            case REMINDER ->
                    new Mail(v.manager(), "Wniosek czeka na akceptację: zaliczka " + v.amountPln() + " zł (" + v.employee() + ", " + v.purpose() + ")");
            case PAID ->
                    new Mail(v.employee(), "Zaliczka wypłacona: " + v.amountPln() + " zł (" + v.purpose() + ")");
            case REJECTED ->
                    new Mail(v.employee(), "Wniosek o zaliczkę odrzucony (" + v.purpose() + "). Komentarz: " + Objects.requireNonNullElse(v.comment(), "-"));
            case OTHER -> new Mail(v.recipient(), v.text());
        };

        boolean sent = sendMessageMock(job.getKey(), mail.to(), mail.subject());

        if (sent) {
            client.newCompleteCommand(job)
                    .variables(Map.of(MAIL_TO, mail.to()))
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

    /** Mock of provider-side idempotency: keys of sent jobs (in memory, single instance, grows unbounded — demo only). */
    private final Set<Long> sentKeys = ConcurrentHashMap.newKeySet();

    /**
     * Dummy method for sending email mock
     * @param idempotencyKey job key — a repeated key is treated as already sent
     * @param to mail recipient
     * @param subject mail subject
     * @return sending result
     */
    private boolean sendMessageMock(long idempotencyKey, String to, String subject) {
        //mock
        if (sentKeys.contains(idempotencyKey)) {
            log.info("[MAIL mock] duplicate {} ignored", idempotencyKey);
            return true;                       // already sent = success, the job can be completed
        }
        if (to == null || to.isBlank()) {
            log.info("[MAIL mock] message sending error - no recipient - {}", subject);
            return false;
        }
        log.info("[MAIL mock] message sent to: {} - {}", to, subject);
        sentKeys.add(idempotencyKey);
        return true;
    }
}
