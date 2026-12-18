package io.github.cobol_cics_address_structuring.legacy_mainframe_project.infrastructure;

import io.github.cobol_cics_address_structuring.legacy_mainframe_project.domain.LegacyCustomer;
import io.github.cobol_cics_address_structuring.legacy_mainframe_project.domain.LegacyCustomerSource;
import org.springframework.web.client.RestClient;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;

/** Lit l'ancien VSAM via l'API HTTP CICS /customers, page par page, en suivant la clé « next ». */
public final class CicsCustomerSource implements LegacyCustomerSource {

    private final RestClient client;
    private final int pageSize;

    public CicsCustomerSource(RestClient client, int pageSize) {
        this.client = client;
        this.pageSize = pageSize;
    }

    @Override
    public Stream<LegacyCustomer> customers() {
        List<LegacyCustomer> customers = new ArrayList<>();

        // Première page : sans "from", CICS commence au début du fichier.
        Page page = fetch(null);
        customers.addAll(page.toDomain());

        // Pages suivantes : on redemande à partir de la clé "next" tant qu'il y en a une.
        while (!page.isLast()) {
            page = fetch(page.next());
            customers.addAll(page.toDomain());
        }
        return customers.stream();
    }


    private Page fetch(String from) {
        Page page = client.get()
                .uri(uri -> uri.queryParamIfPresent("from", Optional.ofNullable(from))
                        .queryParam("count", pageSize)
                        .build())
                .retrieve()
                .body(Page.class);
        return Objects.requireNonNull(page, "Réponse vide de l'API CICS (from=" + from + ")");
    }

    /** Page JSON : {"next":"C0000004","count":3,"customers":[...]}. */
    record Page(List<CustomerJson> customers, String next) {

        /** Pas de clé "next" (absente ou vide) : c'était la dernière page. */
        boolean isLast() {
            return next == null || next.isBlank();
        }

        List<LegacyCustomer> toDomain() {
            return customers.stream().map(CustomerJson::toDomain).toList();
        }
    }

    /** Client JSON : id = CLI-ID, name = CLI-NOM, line1..line3 = ADR-LIGNE(1..3). */
    record CustomerJson(String id, String name, String line1, String line2, String line3) {

        LegacyCustomer toDomain() {
            return new LegacyCustomer(id, name, line1, line2, line3);
        }
    }
}
