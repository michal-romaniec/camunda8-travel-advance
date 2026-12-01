package pl.romaniec.traveladvance.request;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Objects;
import java.util.SortedSet;
import java.util.TreeSet;

/**
 * Mock of the HR system: employee - manager
 */
@Component
@Profile("demo")
public class MockManagerHrService implements ManagerHrService {

    static final String DEFAULT_MANAGER = "demo";

    private static final Map<String, String> MANAGERS = Map.of(
            "anna.pracownik", "jan.kierownik",
            "piotr.pracownik", "jan.kierownik",
            "jan.kierownik", "ewa.dyrektor",
            "ewa.dyrektor", "demo");

    @Override
    public String managerOf(String employee) {
        return MANAGERS.getOrDefault(Objects.requireNonNullElse(employee, DEFAULT_MANAGER), DEFAULT_MANAGER);
    }

    public SortedSet<String> allUsers() {
        SortedSet<String> users = new TreeSet<>(MANAGERS.keySet());
        users.addAll(MANAGERS.values());
        return users;
    }

    public SortedSet<String> managers() {
        return new TreeSet<>(MANAGERS.values());
    }

    public Map<String, String> asMap() {
        return MANAGERS;
    }
}
