package pl.romaniec.traveladvance.processcheck;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;

import static org.assertj.core.api.Assertions.*;

class SimilarityTest {

    @ParameterizedTest
    @CsvSource({
            "'',        abc,        3",
            "kwota,     kwota,      0",
            "kowta,     kwota,      1",
            "kwotaPln,  kwotaPLN,   2",
            "kurs,      kursywa,    3"
    })
    void distance(String a, String b, int expected) {
        assertThat(Similarity.distance(a, b)).isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource({
            "xyz,       abc,        false",
            "kwota,     kwota,      false",
            "kwota,     kwta,       true",
            "kowta,     kwota,      true",
            "kwotaPln,  kwotaPLN,   true",
            "kurs,      kursywa,    false",
            "kwota,     kwotaPL,    false"
    })
    void isLikelyTypo(String a, String b, boolean expected) {
        assertThat(Similarity.isLikelyTypo(a, b)).isEqualTo(expected);
    }

    @Test
    void similarSortsByDistanceAndSkipsDistantNames() {
        List<String> candidates = List.of("kwoty12", "kwoty1", "waluta", "kwotaa");

        assertThat(Similarity.similar("kwota", candidates))
                .containsExactly("kwotaa", "kwoty1");
    }
}
