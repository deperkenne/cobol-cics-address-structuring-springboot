package io.github.cobol_cics_address_structuring.legacy_mainframe_project.domain;

import java.util.Set;

public final class ConfidenceScorer {

    private final int autoThreshold;

    public ConfidenceScorer(int autoThreshold) {
        this.autoThreshold = autoThreshold;
    }

    public int score(Set<Issue> issues) {
        return Math.max(0, 100 - issues.stream().mapToInt(Issue::penalty).sum());
    }

    public Status status(int score) {
        return score >= autoThreshold ? Status.AUTO : Status.REVISION;
    }
}
