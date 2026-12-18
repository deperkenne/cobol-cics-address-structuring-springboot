package io.github.cobol_cics_address_structuring.legacy_mainframe_project.domain;

import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** Règles d'écriture allemandes : casse et abréviation de « Straße ». */
final class GermanText {

    private static final Set<String> LOWERCASE_WORDS =
            Set.of("am", "an", "auf", "bei", "dem", "den", "der", "des", "die", "im", "in", "vom", "von", "zum", "zur");
    private static final Pattern WORD_START = Pattern.compile("(^|-)(\\p{L})");
    private static final Pattern STREET_SUFFIX =
            Pattern.compile("(?i)(?<!\\p{L})(\\p{L}*?)(?:str\\.|str|strasse|straße)(?=\\s|$)");

    private GermanText() {
    }

    /** Vrai si toutes les lettres sont en majuscules, ou toutes en minuscules. */
    static boolean isSingleCase(List<String> texts) {
        String letters = texts.stream()
                .flatMap(t -> t.chars().mapToObj(c -> (char) c))
                .filter(c -> Character.isLetter(c) && c != 'ß')
                .map(String::valueOf)
                .collect(Collectors.joining());
        return !letters.isEmpty()
                && (letters.equals(letters.toUpperCase(Locale.GERMAN)) || letters.equals(letters.toLowerCase(Locale.GERMAN)));
    }

    /** « GOETHESTR. DES 17. JUNI » → « Goethestr. des 17. Juni ». */
    static String titleCase(String text) {
        String[] words = text.toLowerCase(Locale.GERMAN).split(" ");
        for (int i = 0; i < words.length; i++) {
            if (i == 0 || !LOWERCASE_WORDS.contains(words[i])) {
                words[i] = WORD_START.matcher(words[i])
                        .replaceAll(m -> Matcher.quoteReplacement(m.group(1) + m.group(2).toUpperCase(Locale.GERMAN)));
            }
        }
        return String.join(" ", words);
    }

    /** « Goethestr. », « Goethestrasse » → « Goethestraße » ; « Bismarck Str. » → « Bismarck Straße ». */
    static String normalizeStreet(String street) {
        return STREET_SUFFIX.matcher(street)
                .replaceAll(m -> Matcher.quoteReplacement(m.group(1) + (m.group(1).isEmpty() ? "Straße" : "straße")));
    }
}
