package pl.romaniec.traveladvance;

import io.camunda.client.annotation.JobWorker;
import io.camunda.zeebe.model.bpmn.Bpmn;
import io.camunda.zeebe.model.bpmn.BpmnModelInstance;
import io.camunda.zeebe.model.bpmn.instance.zeebe.ZeebeTaskDefinition;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.core.type.filter.AnnotationTypeFilter;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Method;
import java.util.Set;
import java.util.TreeSet;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests are under development. For now, the methods below were prepared by AI.
 *
 * Pilnuje zgodności typów jobów między modelami BPMN a workerami w kodzie.
 * Literówka w typie (np. "przelicz-pnl") nie daje błędu przy deployu — zadanie po prostu czeka
 * na workera, którego nie ma. Ten test łapie to przy buildzie, bez uruchamiania Camundy.
 */
class JobTypesTest {

    @Test
    void kazdyTypZModeluMaWorkera() throws Exception {
        assertThat(typyWKodzie())
                .as("Typy jobów z BPMN bez workera w kodzie")
                .containsAll(typyWModelach());
    }

    @Test
    void kazdyWorkerJestUzywanyWModelu() throws Exception {
        assertThat(typyWModelach())
                .as("Workery, których żaden proces nie używa")
                .containsAll(typyWKodzie());
    }

    static Set<String> typyWModelach() throws IOException {
        Set<String> typy = new TreeSet<>();
        Resource[] pliki = new PathMatchingResourcePatternResolver().getResources("classpath*:/bpmn/*.bpmn");
        assertThat(pliki).as("Pliki BPMN w src/main/resources/bpmn").isNotEmpty();
        for (Resource plik : pliki) {
            try (InputStream in = plik.getInputStream()) {
                BpmnModelInstance model = Bpmn.readModelFromStream(in);
                model.getModelElementsByType(ZeebeTaskDefinition.class)
                        .forEach(td -> typy.add(td.getType()));
            }
        }
        return typy;
    }

    static Set<String> typyWKodzie() throws ClassNotFoundException {
        Set<String> typy = new TreeSet<>();
        ClassPathScanningCandidateComponentProvider skaner = new ClassPathScanningCandidateComponentProvider(false);
        skaner.addIncludeFilter(new AnnotationTypeFilter(Component.class));
        for (BeanDefinition bean : skaner.findCandidateComponents(TravelAdvanceApplication.class.getPackageName())) {
            for (Method metoda : Class.forName(bean.getBeanClassName()).getDeclaredMethods()) {
                JobWorker worker = metoda.getAnnotation(JobWorker.class);
                if (worker != null) {
                    // pusty type = SDK bierze nazwę metody
                    typy.add(worker.type().isEmpty() ? metoda.getName() : worker.type());
                }
            }
        }
        return typy;
    }
}
