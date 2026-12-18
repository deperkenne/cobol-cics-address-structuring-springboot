package io.github.cobol_cics_address_structuring.legacy_mainframe_project.domain;

import java.util.Set;

public record ParsedAddress(StructuredAddress address, Set<Issue> issues) {
}
