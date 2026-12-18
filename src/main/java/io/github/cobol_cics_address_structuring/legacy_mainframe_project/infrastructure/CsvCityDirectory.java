package io.github.cobol_cics_address_structuring.legacy_mainframe_project.infrastructure;

import io.github.cobol_cics_address_structuring.legacy_mainframe_project.domain.CityDirectory;
import org.springframework.core.io.Resource;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Villes connues, lues dans cities.csv : « nom officiel;variante;variante… ».
 * L'écriture ue/oe/ae/ss d'un nom officiel est reconnue d'office ; toute autre variante doit figurer dans le fichier.
 */
public final class CsvCityDirectory implements CityDirectory {

    private final Map<String, String> officialByKey = new HashMap<>();

    public CsvCityDirectory(Resource csv) {
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(csv.getInputStream(), StandardCharsets.UTF_8))) {
            reader.lines().skip(1).filter(line -> !line.isBlank()).forEach(this::register);
        } catch (IOException e) {
            throw new UncheckedIOException("Lecture impossible de " + csv, e);
        }
    }

    @Override
    public Optional<String> officialName(String spelling) {
        return Optional.ofNullable(officialByKey.get(key(spelling)));
    }

    private void register(String line) {
        String[] spellings = line.split(";");
        String official = spellings[0].trim();
        for (String spelling : spellings) {
            officialByKey.put(key(spelling), official);
        }
    }

    private static String key(String spelling) {
        return spelling.trim().toLowerCase(Locale.GERMAN)
                .replace("ä", "ae").replace("ö", "oe").replace("ü", "ue").replace("ß", "ss");
    }
}
