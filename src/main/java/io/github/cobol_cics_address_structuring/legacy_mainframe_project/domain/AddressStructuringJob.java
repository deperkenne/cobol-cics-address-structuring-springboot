package io.github.cobol_cics_address_structuring.legacy_mainframe_project.domain;

import java.util.List;

/** Orchestration : lire les anciens clients, découper, noter, puis transmettre au stockage. */
public final class AddressStructuringJob {

    private final LegacyCustomerSource source;
    private final AddressParser parser;
    private final ConfidenceScorer scorer;
    private final ResultSink sink;

    public AddressStructuringJob(LegacyCustomerSource source, AddressParser parser,
                                 ConfidenceScorer scorer, ResultSink sink) {
        this.source = source;
        this.parser = parser;
        this.scorer = scorer;
        this.sink = sink;
    }

    public Summary run() {
        List<Result> results = source.customers().map(this::structure).toList();
        sink.write(results.stream());
        long auto = results.stream().filter(result -> result.status() == Status.AUTO).count();
        return new Summary(auto, results.size() - auto);
    }

    private Result structure(LegacyCustomer customer) {
        ParsedAddress parsed = parser.parse(customer.adrLignes());
        int score = scorer.score(parsed.issues());
        return new Result(customer, parsed, score, scorer.status(score));
    }
}
