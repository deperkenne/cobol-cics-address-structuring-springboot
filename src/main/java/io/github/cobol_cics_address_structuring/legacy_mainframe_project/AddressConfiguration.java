package io.github.cobol_cics_address_structuring.legacy_mainframe_project;

import io.github.cobol_cics_address_structuring.legacy_mainframe_project.domain.AddressParser;
import io.github.cobol_cics_address_structuring.legacy_mainframe_project.domain.AddressStructuringJob;
import io.github.cobol_cics_address_structuring.legacy_mainframe_project.domain.ConfidenceScorer;
import io.github.cobol_cics_address_structuring.legacy_mainframe_project.domain.Summary;
import io.github.cobol_cics_address_structuring.legacy_mainframe_project.infrastructure.CicsCustomerSource;
import io.github.cobol_cics_address_structuring.legacy_mainframe_project.infrastructure.CsvCityDirectory;
import io.github.cobol_cics_address_structuring.legacy_mainframe_project.infrastructure.CsvResultSink;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.web.client.RestClient;

/** Seul endroit qui relie le domaine à ses adaptateurs (HTTP CICS, fichiers CSV). */
@Configuration
@EnableConfigurationProperties(AddressProperties.class)
class AddressConfiguration {

    private static final Logger log = LoggerFactory.getLogger(AddressConfiguration.class);

    @Bean
    AddressStructuringJob addressStructuringJob(AddressProperties properties, RestClient.Builder http) {
        return new AddressStructuringJob(
                new CicsCustomerSource(http.baseUrl(properties.cicsUrl().toString()).build(), properties.pageSize()),
                new AddressParser(new CsvCityDirectory(new ClassPathResource("cities.csv"))),
                new ConfidenceScorer(properties.autoThreshold()),
                new CsvResultSink(properties.outputDir()));
    }

    @Bean
    CommandLineRunner runJob(AddressStructuringJob job, AddressProperties properties) {
        return args -> {
            Summary summary = job.run();
            log.info("{} adresses AUTO, {} adresses en REVISION, fichiers dans {}",
                    summary.auto(), summary.revision(), properties.outputDir().toAbsolutePath());
        };
    }
}
