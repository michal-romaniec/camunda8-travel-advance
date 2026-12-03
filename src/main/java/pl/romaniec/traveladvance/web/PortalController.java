package pl.romaniec.traveladvance.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.camunda.client.CamundaClient;
import io.camunda.client.api.search.enums.ElementInstanceState;
import io.camunda.client.api.search.enums.ElementInstanceType;
import io.camunda.client.api.search.enums.UserTaskState;
import io.camunda.client.api.search.response.Form;
import io.camunda.client.api.search.response.ProcessInstance;
import io.camunda.client.api.search.response.UserTask;
import io.camunda.client.api.search.response.Variable;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import pl.romaniec.traveladvance.request.MockManagerHrService;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.stream.Collectors;

import pl.romaniec.traveladvance.request.AdvanceRequestJobTypes;

import static pl.romaniec.traveladvance.request.AdvanceRequestVariables.*;

/**
 * PortalController and portal.html are AI-generated components for testing purposes.
 *
 * BFF dla strony testowej /portal.html (role: pracownik, manager, dział płatności, operator).
 *
 * Zadania z formularzem Camundy (linked form) są wyświetlane w przeglądarce przez form-js — tę samą
 * bibliotekę, której używa Tasklist. Backend podaje schemat formularza i zmienne, a po wysłaniu
 * kończy zadanie zmiennymi z formularza. Wszystko przez API Camundy, bez Tasklista.
 *
 * Uwaga: nie ma logowania — login wybiera się na stronie. W prawdziwej aplikacji backend brałby go z sesji.
 */
@RestController
@Profile("demo")
public class PortalController {

    static final String PROCES_WNIOSKU = AdvanceRequestJobTypes.PROCESS_ID;
    /** Zmienne pokazywane na listach (żeby nie ciągnąć wszystkiego). */
    static final List<String> ZMIENNE_LISTY = List.of(
            EMPLOYEE, TRIP_TYPE, PURPOSE, AMOUNT, CURRENCY, AMOUNT_PLN, MANAGER, DECISION, STATUS);

    private final CamundaClient client;
    private final ObjectMapper json;
    private final MockManagerHrService mockManagerHrService;
    private final String operator;

    public PortalController(CamundaClient client, ObjectMapper json, MockManagerHrService mockManagerHrService,
                            @Value("${traveladvance.operator:demo}") String operator) {
        this.client = client;
        this.json = json;
        this.mockManagerHrService = mockManagerHrService;
        this.operator = operator;
    }

    /** Loginy do wyboru na stronie: pracownicy i przełożeni z mocka kadr + operator z konfiguracji. */
    @GetMapping("/api/uzytkownicy")
    public Map<String, Object> uzytkownicy() {
        TreeSet<String> wszyscy = new TreeSet<>(mockManagerHrService.allUsers());
        wszyscy.add(operator);
        return Map.of(
                "wszyscy", wszyscy,
                "przelozeni", mockManagerHrService.managers(),
                "przelozonyDla", mockManagerHrService.asMap(),
                "operator", operator);
    }

    // ---------- pracownik ----------

    /** Nowy wniosek: start procesu. Pierwsze zadanie ("Złożenie wniosku") dostaje wnioskujący. */
    @PostMapping("/api/wnioski")
    public Map<String, Object> nowyWniosek(@RequestParam String wnioskujacy) {
        long key = client.newCreateInstanceCommand()
                .bpmnProcessId(PROCES_WNIOSKU)
                .latestVersion()
                .variables(Map.of(EMPLOYEE, wnioskujacy))
                .send().join()
                .getProcessInstanceKey();
        return Map.of("processInstanceKey", key);
    }

    /** Wnioski pracownika: stan instancji, aktualny etap (aktywne elementy) i najważniejsze zmienne. */
    @GetMapping("/api/wnioski")
    public List<Map<String, Object>> mojeWnioski(@RequestParam String wnioskujacy) {
        // Demo: pobieramy instancje procesu i filtrujemy po zmiennej "wnioskujacy" w aplikacji.
        // API ma też filtr po wartości zmiennej (filter.variables(...)) — przy większej skali lepiej użyć jego.
        List<ProcessInstance> instancje = client.newProcessInstanceSearchRequest()
                .filter(f -> f.processDefinitionId(PROCES_WNIOSKU))
                .send().join().items();
        return instancje.stream()
                .sorted((a, b) -> String.valueOf(b.getStartDate()).compareTo(String.valueOf(a.getStartDate())))
                .map(pi -> {
                    Map<String, Object> zmienne = zmienneInstancji(pi.getProcessInstanceKey());
                    if (!wnioskujacy.equals(zmienne.get(EMPLOYEE))) {
                        return null;
                    }
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("processInstanceKey", pi.getProcessInstanceKey());
                    m.put("stan", String.valueOf(pi.getState()));
                    m.put("incydent", Boolean.TRUE.equals(pi.getHasIncident()));
                    m.put("start", String.valueOf(pi.getStartDate()));
                    m.put("etap", aktualnyEtap(pi.getProcessInstanceKey()));
                    m.put("zmienne", zmienne);
                    return m;
                })
                .filter(java.util.Objects::nonNull)
                .toList();
    }

    // ---------- zadania (pracownik / manager / dział płatności) ----------

    /**
     * Otwarte zadania z formularzem Camundy dla osoby (assignee) albo grupy (candidateGroup).
     * Zadania z formularzem zewnętrznym (operator) obsługuje OperatorController.
     */
    @GetMapping("/api/zadania")
    public List<Map<String, Object>> zadania(@RequestParam(required = false) String assignee,
                                             @RequestParam(required = false) String candidateGroup,
                                             @RequestParam(required = false) Long processInstanceKey) {
        List<UserTask> zadania = client.newUserTaskSearchRequest()
                .filter(f -> {
                    f.state(UserTaskState.CREATED);
                    if (assignee != null && !assignee.isBlank()) f.assignee(assignee);
                    if (candidateGroup != null && !candidateGroup.isBlank()) f.candidateGroup(candidateGroup);
                    if (processInstanceKey != null) f.processInstanceKey(processInstanceKey);
                })
                .send().join().items();
        return zadania.stream()
                .filter(t -> t.getFormKey() != null)
                .map(t -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("key", t.getUserTaskKey());
                    m.put("nazwa", t.getName());
                    m.put("assignee", t.getAssignee());
                    m.put("grupy", t.getCandidateGroups());
                    m.put("processInstanceKey", t.getProcessInstanceKey());
                    m.put("utworzono", String.valueOf(t.getCreationDate()));
                    m.put("zmienne", wybrane(zmienneZadania(t.getUserTaskKey())));
                    return m;
                })
                .toList();
    }

    /** Schemat formularza zadania + zmienne do wypełnienia go (to samo, co robi Tasklist). */
    @GetMapping("/api/zadania/{key}/formularz")
    public Map<String, Object> formularz(@PathVariable long key) throws Exception {
        Form form = client.newUserTaskGetFormRequest(key).send().join();
        Object schemat = form.getSchema() instanceof String s ? json.readValue(s, Map.class) : form.getSchema();
        return Map.of("schemat", schemat, "dane", zmienneZadania(key));
    }

    /**
     * Przyjęcie zadania do realizacji (claim) — zadanie grupowe staje się zadaniem jednej osoby,
     * jak "Assign to me" w Tasklist. allowOverride(false): jeśli ktoś już je przyjął, Camunda odrzuci komendę.
     */
    @PostMapping("/api/zadania/{key}/przyjmij")
    public Map<String, Object> przyjmij(@PathVariable long key, @RequestParam String kto) {
        client.newAssignUserTaskCommand(key).assignee(kto).allowOverride(false).send().join();
        return Map.of("przyjete", key, "przez", kto);
    }

    /** Zakończenie zadania danymi z formularza — tylko przez osobę, która je przyjęła do realizacji. */
    @PostMapping("/api/zadania/{key}/zakoncz")
    public Map<String, Object> zakoncz(@PathVariable long key,
                                       @RequestParam String kto,
                                       @RequestBody Map<String, Object> dane) {
        sprawdzWykonawce(key, kto);
        client.newCompleteUserTaskCommand(key).variables(dane).send().join();
        return Map.of("zakonczone", key);
    }

    private void sprawdzWykonawce(long key, String kto) {
        String assignee = client.newUserTaskGetRequest(key).send().join().getAssignee();
        if (!kto.equals(assignee)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, assignee == null || assignee.isBlank()
                    ? "Zadanie nie jest przyjęte do realizacji — najpierw je przyjmij."
                    : "Zadanie realizuje " + assignee + ".");
        }
    }

    // ---------- pomocnicze ----------

    private String aktualnyEtap(long processInstanceKey) {
        return client.newElementInstanceSearchRequest()
                .filter(f -> f.processInstanceKey(processInstanceKey).state(ElementInstanceState.ACTIVE))
                .send().join().items().stream()
                .filter(e -> e.getType() != ElementInstanceType.PROCESS)
                .map(e -> e.getElementName() != null ? e.getElementName() : e.getElementId())
                .collect(Collectors.joining(", "));
    }

    private Map<String, Object> zmienneInstancji(long processInstanceKey) {
        List<Variable> zmienne = client.newVariableSearchRequest()
                .filter(f -> f.processInstanceKey(processInstanceKey).scopeKey(processInstanceKey))
                .send().join().items();
        return wybrane(naMape(zmienne));
    }

    private Map<String, Object> zmienneZadania(long userTaskKey) {
        return naMape(client.newUserTaskVariableSearchRequest(userTaskKey).withFullValues().send().join().items());
    }

    /** API zwraca wartości zmiennych jako JSON (np. "\"EUR\"", "1500") — zamieniamy na obiekty. */
    private Map<String, Object> naMape(List<Variable> zmienne) {
        Map<String, Object> m = new HashMap<>();
        for (Variable v : zmienne) {
            try {
                m.put(v.getName(), v.getValue() == null ? null : json.readValue(v.getValue(), Object.class));
            } catch (Exception e) {
                m.put(v.getName(), v.getValue());
            }
        }
        return m;
    }

    private static Map<String, Object> wybrane(Map<String, Object> wszystkie) {
        Map<String, Object> m = new LinkedHashMap<>();
        ZMIENNE_LISTY.forEach(n -> { if (wszystkie.get(n) != null) m.put(n, wszystkie.get(n)); });
        return m;
    }
}
