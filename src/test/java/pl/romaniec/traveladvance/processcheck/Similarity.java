package pl.romaniec.traveladvance.processcheck;

import org.apache.commons.text.similarity.DamerauLevenshteinDistance;

import java.util.*;

/**
 * Finds names that look alike, to point at probable typos in the report.
 */
final class Similarity {

    private static final DamerauLevenshteinDistance DAMERAU_LEVENSHTEIN_DISTANCE = new DamerauLevenshteinDistance();
    private Similarity() {
    }

    /**
     * Damerau-Levenshtein distance (optimal string alignment variant): the minimum number of
     * single-character insertions, deletions, substitutions and transpositions of two adjacent
     * characters needed to turn {@code a} into {@code b}.
     * Uses commons-text DamerauLevenshteinDistance (no threshold).
     */
    static int distance(String a, String b) {
        return DAMERAU_LEVENSHTEIN_DISTANCE.apply(a, b);
    }

    /**
     * Almost certainly a typo: different names that are equal ignoring case,
     * or differ by one edit (including a transposition). Such pairs fail the test,
     * unless the pair is accepted in the baseline section {@code similar-ok} (e.g. amount / amounts).
     */
    static boolean isLikelyTypo(String a, String b) {
        return !a.equals(b) && (a.equalsIgnoreCase(b) || distance(a, b) == 1);
    }

    /**
     * Candidates similar to {@code name}, for the report.
     */
    static List<String> similar(String name, Collection<String> candidates) {
        String nameLower = name.toLowerCase(Locale.ROOT);
        return candidates.stream().filter(c -> distance(nameLower, c.toLowerCase(Locale.ROOT)) <= 2)
                .sorted(Comparator.comparingInt(c -> distance(nameLower, c.toLowerCase(Locale.ROOT))))
                .toList();

    }
}
