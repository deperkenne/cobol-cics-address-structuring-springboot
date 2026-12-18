package io.github.cobol_cics_address_structuring.legacy_mainframe_project.infrastructure;

import io.github.cobol_cics_address_structuring.legacy_mainframe_project.domain.Issue;
import io.github.cobol_cics_address_structuring.legacy_mainframe_project.domain.Result;
import io.github.cobol_cics_address_structuring.legacy_mainframe_project.domain.ResultSink;
import io.github.cobol_cics_address_structuring.legacy_mainframe_project.domain.Status;
import io.github.cobol_cics_address_structuring.legacy_mainframe_project.domain.StructuredAddress;

import java.io.BufferedWriter;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Écrit deux fichiers séparés : AUTO (chargé directement dans le nouveau VSAM) et REVISION (relu par un humain).
 * Les 8 premières colonnes sont identiques dans les deux fichiers : un même batch de chargement lit l'un ou l'autre.
 */
public final class CsvResultSink implements ResultSink {

    static final String AUTO_FILE = "adresses-structurees.csv";
    static final String REVIEW_FILE = "adresses-a-revoir.csv";
    private static final String HEADER = "customerId;StrtNm;BldgNb;PstBx;PstCd;TwnNm;Ctry;CareOf;score";

    private final Path directory;

    public CsvResultSink(Path directory) {
        this.directory = directory;
    }

    @Override
    public void write(Stream<Result> results) {
        try {
            Files.createDirectories(directory);
            try (BufferedWriter auto = Files.newBufferedWriter(directory.resolve(AUTO_FILE), StandardCharsets.UTF_8);
                 BufferedWriter review = Files.newBufferedWriter(directory.resolve(REVIEW_FILE), StandardCharsets.UTF_8)) {
                auto.write(HEADER + "\n");
                review.write(HEADER + ";issues;line1;line2;line3\n");
                results.forEach(result -> writeLine(result.status() == Status.AUTO ? auto : review, result));
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void writeLine(BufferedWriter writer, Result result) {
        try {
            writer.write(String.join(";", columns(result)) + "\n");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static List<String> columns(Result result) {
        StructuredAddress a = result.parsed().address();
        List<String> columns = new ArrayList<>(Stream.of(result.customer().cliId(), a.streetName(), a.buildingNumber(),
                        a.postBox(), a.postCode(), a.townName(), a.country(), a.careOf())
                .map(value -> value == null ? "" : value)
                .toList());
        columns.add(String.valueOf(result.score()));
        if (result.status() == Status.REVISION) {
            columns.add(result.parsed().issues().stream().map(Issue::name).collect(Collectors.joining("|")));
            result.customer().adrLignes().forEach(line -> columns.add(quoted(line)));
        }
        return columns;
    }

    /** Lignes d'origine : texte libre, échappé selon la RFC 4180. Les champs structurés n'en ont pas besoin. */
    private static String quoted(String line) {
        return "\"" + (line == null ? "" : line.replace("\"", "\"\"")) + "\"";
    }
}
