package io.github.cobol_cics_address_structuring.legacy_mainframe_project.domain;

import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class ConfidenceScorerTest {

    private final ConfidenceScorer scorer = new ConfidenceScorer(80);

    @Test
    void scoreIsHundredMinusPenalties() {
        assertThat(scorer.score(Set.of())).isEqualTo(100);
        assertThat(scorer.score(Set.of(Issue.AMBIGUOUS_STREET, Issue.CITY_SPELLING))).isEqualTo(80);
    }

    @Test
    void scoreNeverGoesBelowZero() {
        assertThat(scorer.score(EnumSet.allOf(Issue.class))).isZero();
    }

    @Test
    void thresholdIsInclusive() {
        assertThat(scorer.status(80)).isEqualTo(Status.AUTO);
        assertThat(scorer.status(79)).isEqualTo(Status.REVISION);
    }
}
