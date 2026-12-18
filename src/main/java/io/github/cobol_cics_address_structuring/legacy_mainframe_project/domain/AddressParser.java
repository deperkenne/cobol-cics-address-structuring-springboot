package io.github.cobol_cics_address_structuring.legacy_mainframe_project.domain;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Découpe une adresse libre en champs ISO 20022. Chaque morceau est reconnu à sa forme, jamais à sa position.
 * Ce qui n'est pas reconnu est signalé, jamais deviné.
 */
public final class AddressParser {

    private static final Pattern CARE_OF = Pattern.compile("(?i)c/o\\s+(.+)");
    private static final Pattern POST_BOX = Pattern.compile("(?i)postfach\\s+(\\d[\\d ]*)");
    private static final Pattern POSTCODE_TOWN = Pattern.compile("(?:(\\p{L}{1,2})-)?(\\d{4,5})(?:\\s+(.+))?");
    private static final Pattern STREET_AND_NUMBER =
            Pattern.compile("(.+?)\\s+(\\d{1,4}\\s?\\p{L}?(?:\\s?[-/]\\s?\\d{1,4}\\s?\\p{L}?)?)");
    private static final Pattern STREET_NAME =
            Pattern.compile("(?i).*(straße|weg|platz|allee|gasse|ring|damm|ufer|chaussee|pfad|steig)");

    private final CityDirectory cities;

    public AddressParser(CityDirectory cities) {
        this.cities = cities;
    }

    public ParsedAddress parse(List<String> lines) {
        List<String> chunks = lines.stream()
                .filter(Objects::nonNull)
                .flatMap(line -> Arrays.stream(line.split("[,;]")))
                .map(chunk -> chunk.trim().replaceAll("\\s+", " "))
                .filter(chunk -> !chunk.isEmpty())
                .toList();
        boolean recase = GermanText.isSingleCase(chunks);
        Draft draft = new Draft();

        chunks.forEach(chunk -> draft.classify(recase ? GermanText.titleCase(chunk) : chunk));
        return draft.finish();
    }

    private record Street(String name, String number) {
    }

    /** État mutable d'un seul découpage. */
    private final class Draft {

        private final List<Street> streets = new ArrayList<>();
        private final Set<Issue> issues = EnumSet.noneOf(Issue.class);
        private String careOf;
        private String postBox;
        private String postCode;
        private String town;
        private String country;

        void classify(String chunk) {
            // Un guillemet casserait le CSV relu par le batch COBOL : le morceau part en revue.
            boolean recognized = !chunk.contains("\"")
                    && (careOf(chunk) || postBox(chunk) || country(chunk) || postcodeAndTown(chunk)
                    || street(chunk) || town(chunk));
            if (!recognized) {
                issues.add(Issue.UNRECOGNIZED_TEXT);
            }
        }

        private boolean careOf(String chunk) {
            Matcher m = CARE_OF.matcher(chunk);
            if (careOf != null || !m.matches()) {
                return false;
            }
            careOf = m.group(1);
            return true;
        }

        private boolean postBox(String chunk) {
            Matcher m = POST_BOX.matcher(chunk);
            if (postBox != null || !m.matches()) {
                return false;
            }
            postBox = m.group(1).trim();
            return true;
        }

        private boolean country(String chunk) {
            return chunk.length() >= 2 && Countries.code(chunk).map(this::setCountry).orElse(false);
        }

        private boolean setCountry(String code) {
            if (country != null && !country.equals(code)) {
                return false;
            }
            country = code;
            return true;
        }

        private boolean postcodeAndTown(String chunk) {
            Matcher m = POSTCODE_TOWN.matcher(chunk);
            if (postCode != null || !m.matches()) {
                return false;
            }
            String prefix = m.group(1);
            if (prefix != null && !Countries.code(prefix).map(this::setCountry).orElse(false)) {
                return false;
            }
            postCode = m.group(2);
            if (m.group(3) != null && town == null) {
                town = m.group(3);
            }
            return true;
        }

        private boolean street(String chunk) {
            String normalized = GermanText.normalizeStreet(chunk);
            Matcher m = STREET_AND_NUMBER.matcher(normalized);
            if (m.matches()) {
                streets.add(new Street(m.group(1), m.group(2).replace(" ", "").toLowerCase(Locale.GERMAN)));
                return true;
            }
            if (STREET_NAME.matcher(normalized).matches()) {
                streets.add(new Street(normalized, null));
                return true;
            }
            return false;
        }

        private boolean town(String chunk) {
            if (town != null || cities.officialName(chunk).isEmpty()) {
                return false;
            }
            town = chunk;
            return true;
        }

        ParsedAddress finish() {
            String ctry = country == null ? Countries.GERMANY : country;
            boolean german = ctry.equals(Countries.GERMANY);
            if (!german) {
                issues.add(Issue.FOREIGN_COUNTRY);
            }
            if (postCode == null) {
                issues.add(Issue.POSTCODE_MISSING);
            } else if (german && postCode.length() != 5) {
                issues.add(Issue.POSTCODE_INVALID);
            }
            String townName = german ? officialTown() : town;
            Street street = chooseStreet();
            if (postBox == null && (street == null || street.number() == null)) {
                issues.add(Issue.BUILDING_NUMBER_MISSING);
            }
            StructuredAddress address = new StructuredAddress(
                    street == null ? null : street.name(), street == null ? null : street.number(),
                    postBox, postCode, townName, ctry, careOf);
            return new ParsedAddress(address, Collections.unmodifiableSet(issues));
        }

        private String officialTown() {
            Optional<String> official = town == null ? Optional.empty() : cities.officialName(town);
            if (official.isEmpty()) {
                issues.add(Issue.UNKNOWN_CITY);
                return town;
            }
            if (!official.get().equalsIgnoreCase(town)) {
                issues.add(Issue.CITY_SPELLING);
            }
            return official.get();
        }

        /** Plusieurs candidats : on propose le premier qui ressemble à une rue, mais on le signale. */
        private Street chooseStreet() {
            if (streets.size() > 1) {
                issues.add(Issue.AMBIGUOUS_STREET);
            }
            return streets.stream()
                    .filter(s -> STREET_NAME.matcher(s.name()).matches())
                    .findFirst()
                    .orElse(streets.isEmpty() ? null : streets.getFirst());
        }
    }
}
