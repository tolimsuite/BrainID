package cn.tolim.brainid.protocol.scim.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ScimPageTest {

    @Test
    void interpretsPagingValuesBelowTheMinimumAsTheMinimum() {
        ScimPage zeroBased = new ScimPage(0, 10);
        ScimPage negative = new ScimPage(-4, 10);

        assertThat(zeroBased.startIndex()).isEqualTo(ScimPage.DEFAULT_START_INDEX);
        assertThat(zeroBased.offset()).isZero();
        assertThat(negative.startIndex()).isEqualTo(ScimPage.DEFAULT_START_INDEX);
    }

    @Test
    void interpretsANegativeCountAsZero() {
        assertThat(new ScimPage(1, -1).count()).isZero();
    }

    @Test
    void keepsAZeroCount() {
        assertThat(new ScimPage(1, 0).count()).isZero();
    }

    @Test
    void capsTheCount() {
        assertThat(new ScimPage(1, ScimPage.MAX_COUNT + 500).count())
                .isEqualTo(ScimPage.MAX_COUNT);
    }

    @Test
    void computesTheOffsetFromTheOneBasedStartIndex() {
        assertThat(new ScimPage(3, 10).offset()).isEqualTo(2);
    }
}