package io.github.cobol_cics_address_structuring.legacy_mainframe_project.domain;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

class AddressStructuringJobTest {

    @Test
    void structuresEveryCustomerAndSortsByStatus() {
        CityDirectory cities = spelling -> Optional.ofNullable(Map.of("Leipzig", "Leipzig").get(spelling));
        LegacyCustomerSource source = () -> Stream.of(
                new LegacyCustomer("C0000001", "Max Fuchs", "Goethestraße 5", "04109 Leipzig", " "),
                new LegacyCustomer("C0000002", "Sophie Krause", "Goethestraße 5", "4109 Leipzig", " "));
        List<Result> written = new ArrayList<>();

        Summary summary = new AddressStructuringJob(source, new AddressParser(cities), new ConfidenceScorer(80),
                results -> results.forEach(written::add)).run();

        assertThat(summary).isEqualTo(new Summary(1, 1));
        assertThat(written).extracting(Result::score).containsExactly(100, 60);
        assertThat(written).extracting(Result::status).containsExactly(Status.AUTO, Status.REVISION);
    }
}
