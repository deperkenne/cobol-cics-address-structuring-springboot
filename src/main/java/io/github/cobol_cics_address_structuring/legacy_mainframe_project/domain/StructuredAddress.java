package io.github.cobol_cics_address_structuring.legacy_mainframe_project.domain;

/** Adresse structurée ISO 20022. Un champ absent vaut null. */
public record StructuredAddress(
        String streetName,
        String buildingNumber,
        String postBox,
        String postCode,
        String townName,
        String country,
        String careOf) {
}
