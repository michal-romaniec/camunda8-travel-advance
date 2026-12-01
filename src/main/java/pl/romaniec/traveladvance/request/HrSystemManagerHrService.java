package pl.romaniec.traveladvance.request;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("!demo")
public class HrSystemManagerHrService implements ManagerHrService {

    @Override
    public String managerOf(String employee) {
        throw new UnsupportedOperationException("Not implemented yet");
    }
}
