package pl.romaniec.traveladvance;

import io.camunda.client.annotation.Deployment;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@Deployment(resources = {
        "classpath*:/bpmn/*.bpmn",
        "classpath*:/dmn/*.dmn",
        "classpath*:/forms/*.form"
})
public class TravelAdvanceApplication {

    public static void main(String[] args) {
        SpringApplication.run(TravelAdvanceApplication.class, args);
    }
}
