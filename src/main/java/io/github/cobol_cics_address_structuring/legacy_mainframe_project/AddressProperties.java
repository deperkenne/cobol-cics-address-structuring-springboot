package io.github.cobol_cics_address_structuring.legacy_mainframe_project;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.net.URI;
import java.nio.file.Path;

@ConfigurationProperties("address")
public record AddressProperties(int autoThreshold, URI cicsUrl, int pageSize, Path outputDir) {
}
