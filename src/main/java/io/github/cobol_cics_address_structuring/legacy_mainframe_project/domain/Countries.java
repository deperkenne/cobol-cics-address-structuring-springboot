package io.github.cobol_cics_address_structuring.legacy_mainframe_project.domain;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/** Écritures de pays reconnues (nom, code ISO, préfixe postal) → code ISO 3166 à 2 lettres. */
final class Countries {

    static final String GERMANY = "DE";

    private static final Map<String, List<String>> SPELLINGS = Map.of(
            GERMANY, List.of("D", "DE", "Deutschland", "Germany", "BRD"),
            "AT", List.of("A", "AT", "Österreich", "Oesterreich", "Austria"),
            "CH", List.of("CH", "Schweiz", "Switzerland", "Suisse"),
            "FR", List.of("F", "FR", "Frankreich", "France"),
            "NL", List.of("NL", "Niederlande", "Netherlands"),
            "BE", List.of("B", "BE", "Belgien", "Belgium"),
            "LU", List.of("L", "LU", "Luxemburg", "Luxembourg"),
            "DK", List.of("DK", "Dänemark", "Denmark"),
            "PL", List.of("PL", "Polen", "Poland"),
            "CZ", List.of("CZ", "Tschechien", "Czechia"));

    private static final Map<String, String> CODES = new HashMap<>();

    static {
        SPELLINGS.forEach((code, spellings) -> spellings.forEach(s -> CODES.put(key(s), code)));
    }

    private Countries() {
    }

    static Optional<String> code(String spelling) {
        return Optional.ofNullable(CODES.get(key(spelling)));
    }

    private static String key(String spelling) {
        return spelling.toUpperCase(Locale.GERMAN);
    }
}
