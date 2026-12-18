package io.github.cobol_cics_address_structuring.legacy_mainframe_project.domain;

import io.github.cobol_cics_address_structuring.legacy_mainframe_project.infrastructure.CsvCityDirectory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.core.io.ClassPathResource;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class AddressParserTest {

    private final AddressParser parser = new AddressParser(new CsvCityDirectory(new ClassPathResource("cities.csv")));

    private ParsedAddress parse(String... lines) {
        return parser.parse(List.of(lines));
    }

    @Test
    void cleanAddressHasNoIssue() {
        ParsedAddress parsed = parse("Goethestraße 5", "90402 Nürnberg", "");

        assertThat(parsed.address()).isEqualTo(
                new StructuredAddress("Goethestraße", "5", null, "90402", "Nürnberg", "DE", null));
        assertThat(parsed.issues()).isEmpty();
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "Goethestr. 5      | Goethestraße",
            "Goethestr 5       | Goethestraße",
            "Goethestrasse 5   | Goethestraße",
            "Bismarck Str. 5   | Bismarck Straße",
            "Bismarck Strasse 5| Bismarck Straße"})
    void streetAbbreviationsBecomeStrasse(String line, String street) {
        assertThat(parse(line, "90402 Nürnberg").address().streetName()).isEqualTo(street);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "Lindenweg 12   | 12",
            "Lindenweg 12a  | 12a",
            "Lindenweg 12 a | 12a",
            "Lindenweg 12-14| 12-14",
            "Lindenweg 7/1  | 7/1"})
    void buildingNumberForms(String line, String number) {
        ParsedAddress parsed = parse(line, "90402 Nürnberg");

        assertThat(parsed.address().streetName()).isEqualTo("Lindenweg");
        assertThat(parsed.address().buildingNumber()).isEqualTo(number);
        assertThat(parsed.issues()).isEmpty();
    }

    @Test
    void careOfGoesToItsOwnField() {
        ParsedAddress parsed = parse("c/o Firma Müller", "Goethestraße 5", "90402 Nürnberg");

        assertThat(parsed.address().careOf()).isEqualTo("Firma Müller");
        assertThat(parsed.address().streetName()).isEqualTo("Goethestraße");
        assertThat(parsed.issues()).isEmpty();
    }

    @Test
    void postBoxNeedsNoBuildingNumber() {
        ParsedAddress parsed = parse("Postfach 10 20 30", "90402 Nürnberg");

        assertThat(parsed.address().postBox()).isEqualTo("10 20 30");
        assertThat(parsed.address().buildingNumber()).isNull();
        assertThat(parsed.issues()).isEmpty();
    }

    @Test
    void missingBuildingNumberIsReported() {
        assertThat(parse("Goethestraße", "90402 Nürnberg").issues()).containsExactly(Issue.BUILDING_NUMBER_MISSING);
    }

    @ParameterizedTest
    @ValueSource(strings = {"D-90402 Nürnberg", "DE-90402 Nürnberg"})
    void germanPostcodePrefixIsRemoved(String line) {
        ParsedAddress parsed = parse("Goethestraße 5", line);

        assertThat(parsed.address().postCode()).isEqualTo("90402");
        assertThat(parsed.address().country()).isEqualTo("DE");
        assertThat(parsed.issues()).isEmpty();
    }

    @Test
    void fourDigitGermanPostcodeIsInvalid() {
        ParsedAddress parsed = parse("Goethestraße 5", "4109 Leipzig");

        assertThat(parsed.address().postCode()).isEqualTo("4109");
        assertThat(parsed.issues()).containsExactly(Issue.POSTCODE_INVALID);
    }

    @Test
    void missingPostcodeIsReported() {
        assertThat(parse("Goethestraße 5", "Nürnberg").issues()).containsExactly(Issue.POSTCODE_MISSING);
    }

    @Test
    void transliteratedCityIsRecognizedAndReported() {
        ParsedAddress parsed = parse("Goethestraße 5", "90402 Nuernberg");

        assertThat(parsed.address().townName()).isEqualTo("Nürnberg");
        assertThat(parsed.issues()).containsExactly(Issue.CITY_SPELLING);
    }

    @Test
    void spellingWithoutUmlautIsAcceptedOnlyIfListed() {
        assertThat(parse("Goethestraße 5", "90402 Nurnberg").address().townName()).isEqualTo("Nürnberg");
        assertThat(parse("Goethestraße 5", "97070 Wurzburg").address().townName()).isEqualTo("Würzburg");

        ParsedAddress unlisted = parse("Goethestraße 5", "90762 Furtt");
        assertThat(unlisted.address().townName()).isEqualTo("Furtt");
        assertThat(unlisted.issues()).containsExactly(Issue.UNKNOWN_CITY);
    }

    @ParameterizedTest
    @ValueSource(strings = {"DE", "Deutschland", "Germany", "BRD"})
    void germanCountrySpellings(String country) {
        ParsedAddress parsed = parse("Goethestraße 5", "90402 Nürnberg", country);

        assertThat(parsed.address().country()).isEqualTo("DE");
        assertThat(parsed.issues()).isEmpty();
    }

    @Test
    void foreignAddressAlwaysGoesToReview() {
        ParsedAddress parsed = parse("Mariahilfer Straße 12", "1060 Wien", "Österreich");

        assertThat(parsed.address().country()).isEqualTo("AT");
        assertThat(parsed.address().postCode()).isEqualTo("1060");
        assertThat(parsed.issues()).containsExactly(Issue.FOREIGN_COUNTRY);
    }

    @Test
    void foreignPostcodePrefixSetsCountry() {
        assertThat(parse("Bahnhofstrasse 1", "CH-8001 Zürich").address().country()).isEqualTo("CH");
    }

    @Test
    void linesInAnyOrder() {
        ParsedAddress parsed = parse("90402 Nürnberg", "Deutschland", "Goethestr. 5");

        assertThat(parsed.address()).isEqualTo(
                new StructuredAddress("Goethestraße", "5", null, "90402", "Nürnberg", "DE", null));
        assertThat(parsed.issues()).isEmpty();
    }

    @Test
    void everythingOnOneCommaSeparatedLine() {
        ParsedAddress parsed = parse("c/o Firma Müller, Goethestr. 5, 90402 Nürnberg", "", "");

        assertThat(parsed.address()).isEqualTo(
                new StructuredAddress("Goethestraße", "5", null, "90402", "Nürnberg", "DE", "Firma Müller"));
    }

    @Test
    void upperCaseAddressIsRecased() {
        ParsedAddress parsed = parse("GOETHESTR. 5", "90402 NÜRNBERG");

        assertThat(parsed.address().streetName()).isEqualTo("Goethestraße");
        assertThat(parsed.address().townName()).isEqualTo("Nürnberg");
        assertThat(parsed.issues()).isEmpty();
    }

    @Test
    void lowerCaseAddressIsRecasedKeepingGermanParticles() {
        ParsedAddress parsed = parse("straße des 17. juni 12 a", "10623 berlin");

        assertThat(parsed.address().streetName()).isEqualTo("Straße des 17. Juni");
        assertThat(parsed.address().buildingNumber()).isEqualTo("12a");
    }

    @ParameterizedTest
    @ValueSource(strings = {"3. OG", "Hinterhaus"})
    void extraTextIsReportedNeverGuessed(String extra) {
        ParsedAddress parsed = parse("Goethestraße 5", extra, "90402 Nürnberg");

        assertThat(parsed.address()).isEqualTo(
                new StructuredAddress("Goethestraße", "5", null, "90402", "Nürnberg", "DE", null));
        assertThat(parsed.issues()).containsExactly(Issue.UNRECOGNIZED_TEXT);
    }

    @Test
    void severalStreetCandidatesAreReported() {
        ParsedAddress parsed = parse("Wohnung 3", "Goethestraße 5", "90402 Nürnberg");

        assertThat(parsed.address().streetName()).isEqualTo("Goethestraße");
        assertThat(parsed.issues()).containsExactly(Issue.AMBIGUOUS_STREET);
    }

    @Test
    void quoteCharacterIsNeverCopiedIntoAField() {
        ParsedAddress parsed = parse("\"Am Markt\" 3", "90402 Nürnberg");

        assertThat(parsed.address().streetName()).isNull();
        assertThat(parsed.issues()).contains(Issue.UNRECOGNIZED_TEXT);
    }
}
