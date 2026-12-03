package pl.romaniec.traveladvance.web;

import io.camunda.client.CamundaClient;
import io.camunda.client.api.search.enums.UserTaskState;
import io.camunda.client.api.search.response.UserTask;
import io.camunda.client.api.search.response.Variable;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import pl.romaniec.traveladvance.nbp.ExchangeRateJobTypes;

import static pl.romaniec.traveladvance.nbp.ExchangeRateVariables.*;

/**
 * Controller for operator 'external app' (externalReference = "import-nbp-operator")
 *
 */
@RestController
public class OperatorController {

    static final String FORM = "import-nbp-operator";

    private final CamundaClient client;

    public OperatorController(CamundaClient client) {
        this.client = client;
    }

    @PostMapping("/operator/import")
    public Map<String, Object> startImport(@RequestParam String operator) {
        long key = client.newCreateInstanceCommand()
                .bpmnProcessId(ExchangeRateJobTypes.PROCESS_ID)
                .latestVersion()
                .variables(Map.of(OPERATOR, operator))
                .send().join()
                .getProcessInstanceKey();
        return Map.of("processInstanceKey", key);
    }

    @GetMapping("/operator/zadania")
    public List<Map<String, Object>> tasks(@RequestParam(defaultValue = "demo") String operator) {
        List<UserTask> tasks = client.newUserTaskSearchRequest()
                .filter(f -> f.assignee(operator).state(UserTaskState.CREATED))
                .send()
                .join()
                .items();
        return tasks.stream()
                .filter(t -> FORM.equals(t.getExternalFormReference()))
                .map(this::taskDescription)
                .toList();
    }

    @PostMapping("/operator/zadania/{key}/kursy")
    public Map<String, Object> saveRates(@PathVariable long key,
                                           @RequestParam double rateEur,
                                           @RequestParam double rateUsd,
                                           @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate tableDate) {
        if (rateEur <= 0 || rateUsd <= 0) {
            throw new IllegalArgumentException("Kursy muszą być większe od zera");
        }
        if (tableDate.isAfter(LocalDate.now())) {
            throw new IllegalArgumentException("Data opublikowania tabeli nie może być z przyszłości");
        }
        Map<String, Object> zmienne = new HashMap<>();
        zmienne.put(SAVE_MODE, "RECZNY");
        zmienne.put(RATE_EUR, rateEur);
        zmienne.put(RATE_USD, rateUsd);
        zmienne.put(TABLE_DATE, tableDate.toString());
        return completeTask(key, zmienne);
    }

    @PostMapping("/operator/zadania/{key}/ponow")
    public Map<String, Object> restartImport(@PathVariable long key) {
        return completeTask(key, Map.of(SAVE_MODE, "PONOW"));
    }

    private Map<String, Object> completeTask(long key, Map<String, Object> variables) {
        client.newCompleteUserTaskCommand(key).variables(variables).send().join(); //camunda error if task is finished
        return Map.of("zakonczone", key, "zmienne", variables);
    }

    private Map<String, Object> taskDescription(UserTask t) {
        Map<String, Object> m = new HashMap<>();
        m.put("key", t.getUserTaskKey());
        m.put("nazwa", t.getName());
        m.put("utworzono", String.valueOf(t.getCreationDate()));
        m.put("processInstanceKey", t.getProcessInstanceKey());
        m.put("bladNbp", errorMessageFromVariable(t.getUserTaskKey(), ERROR_MESSAGE));
        return m;
    }

    private String errorMessageFromVariable(long userTaskKey, String variableName) {
        List<Variable> v = client.newUserTaskVariableSearchRequest(userTaskKey)
                .filter(f -> f.name(variableName))
                .send()
                .join()
                .items();
        if (v.isEmpty() || v.get(0).getValue() == null) {
            return null;
        }
        String res = v.get(0).getValue();
        return res.startsWith("\"") && res.endsWith("\"") && res.length() >= 2
                ? res.substring(1, res.length() - 1)
                : res;
    }
}
