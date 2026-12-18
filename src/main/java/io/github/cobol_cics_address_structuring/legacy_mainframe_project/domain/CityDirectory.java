package io.github.cobol_cics_address_structuring.legacy_mainframe_project.domain;

import java.util.Optional;

public interface CityDirectory {

    /** Nom officiel de la ville pour une écriture acceptée, vide si la ville est inconnue. */
    Optional<String> officialName(String spelling);
}
