package io.github.cobol_cics_address_structuring.legacy_mainframe_project.domain;

import java.util.Arrays;
import java.util.List;

/** Un client de l'ancien VSAM : CLI-ID, CLI-NOM et ADR-LIGNE(1..3), 3 lignes libres de 35 caractères. */
public record LegacyCustomer(String cliId, String cliNom, String adrLigne1, String adrLigne2, String adrLigne3) {

    public List<String> adrLignes() {
        return Arrays.asList(adrLigne1, adrLigne2, adrLigne3);
    }
}
