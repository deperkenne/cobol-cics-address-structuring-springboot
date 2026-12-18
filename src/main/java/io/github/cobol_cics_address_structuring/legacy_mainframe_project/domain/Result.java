package io.github.cobol_cics_address_structuring.legacy_mainframe_project.domain;

public record Result(LegacyCustomer customer, ParsedAddress parsed, int score, Status status) {
}
