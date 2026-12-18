package io.github.cobol_cics_address_structuring.legacy_mainframe_project.domain;

/** Défauts détectés pendant le découpage, avec leur pénalité sur le score de confiance. */
public enum Issue {
    FOREIGN_COUNTRY(50),
    POSTCODE_MISSING(40),
    POSTCODE_INVALID(40),
    UNKNOWN_CITY(30),
    BUILDING_NUMBER_MISSING(25),
    UNRECOGNIZED_TEXT(25),
    AMBIGUOUS_STREET(15),
    CITY_SPELLING(5);

    private final int penalty;

    Issue(int penalty) {
        this.penalty = penalty;
    }

    public int penalty() {
        return penalty;
    }
}
