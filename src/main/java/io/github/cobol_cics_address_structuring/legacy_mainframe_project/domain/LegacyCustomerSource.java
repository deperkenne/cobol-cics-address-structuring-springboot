package io.github.cobol_cics_address_structuring.legacy_mainframe_project.domain;

import java.util.stream.Stream;

public interface LegacyCustomerSource {

    Stream<LegacyCustomer> customers();
}
