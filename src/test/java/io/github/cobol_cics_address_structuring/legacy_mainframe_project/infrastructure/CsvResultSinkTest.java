package io.github.cobol_cics_address_structuring.legacy_mainframe_project.infrastructure;

import io.github.cobol_cics_address_structuring.legacy_mainframe_project.domain.Issue;
import io.github.cobol_cics_address_structuring.legacy_mainframe_project.domain.LegacyCustomer;
import io.github.cobol_cics_address_structuring.legacy_mainframe_project.domain.ParsedAddress;
import io.github.cobol_cics_address_structuring.legacy_mainframe_project.domain.Result;
import io.github.cobol_cics_address_structuring.legacy_mainframe_project.domain.Status;
import io.github.cobol_cics_address_structuring.legacy_mainframe_project.domain.StructuredAddress;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumSet;
import java.util.Set;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

class CsvResultSinkTest {

    @TempDir
    Path dir;

    @Test
    void autoAndReviewGoToSeparateFilesWithSameLeadingColumns() throws IOException {
        Result auto = new Result(
                new LegacyCustomer("C0000001", "Max Fuchs", "Goethestr. 5", "90402 Nürnberg", " "),
                new ParsedAddress(new StructuredAddress("Goethestraße", "5", null, "90402", "Nürnberg", "DE", null), Set.of()),
                100, Status.AUTO);
        Result review = new Result(
                new LegacyCustomer("C0000002", "Sophie Krause", "Goethestr. 5; 3. OG", "4109 \"Leipzig\"", " "),
                new ParsedAddress(new StructuredAddress("Goethestraße", "5", null, "4109", null, "DE", null),
                        EnumSet.of(Issue.POSTCODE_INVALID, Issue.UNRECOGNIZED_TEXT)),
                35, Status.REVISION);

        new CsvResultSink(dir).write(Stream.of(auto, review));

        assertThat(Files.readAllLines(dir.resolve(CsvResultSink.AUTO_FILE), StandardCharsets.UTF_8)).containsExactly(
                "customerId;StrtNm;BldgNb;PstBx;PstCd;TwnNm;Ctry;CareOf;score",
                "C0000001;Goethestraße;5;;90402;Nürnberg;DE;;100");
        assertThat(Files.readAllLines(dir.resolve(CsvResultSink.REVIEW_FILE), StandardCharsets.UTF_8)).containsExactly(
                "customerId;StrtNm;BldgNb;PstBx;PstCd;TwnNm;Ctry;CareOf;score;issues;line1;line2;line3",
                "C0000002;Goethestraße;5;;4109;;DE;;35;POSTCODE_INVALID|UNRECOGNIZED_TEXT;"
                        + "\"Goethestr. 5; 3. OG\";\"4109 \"\"Leipzig\"\"\";\" \"");
    }
}
