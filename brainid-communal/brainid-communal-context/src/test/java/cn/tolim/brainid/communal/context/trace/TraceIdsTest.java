package cn.tolim.brainid.communal.context.trace;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class TraceIdsTest {

    @Test
    void createsThirtyTwoCharacterHexTraceId() {
        assertThat(TraceIds.newTraceId()).hasSize(32).matches("[0-9a-f]{32}");
    }

    @Test
    void createsDistinctTraceIds() {
        assertThat(TraceIds.newTraceId()).isNotEqualTo(TraceIds.newTraceId());
    }

    @Test
    void validatesTraceIds() {
        assertThat(TraceIds.isValid(TraceIds.newTraceId())).isTrue();
        assertThat(TraceIds.isValid("4bf92f3577b34da6a3ce929d0e0e4736")).isTrue();
        assertThat(TraceIds.isValid(null)).isFalse();
        assertThat(TraceIds.isValid("4BF92F3577B34DA6A3CE929D0E0E4736")).isFalse();
        assertThat(TraceIds.isValid("4bf92f3577b34da6a3ce929d0e0e473")).isFalse();
        assertThat(TraceIds.isValid("00000000000000000000000000000000")).isFalse();
    }

    @Test
    void createsDistinctSixteenCharacterParentIds() {
        String first = TraceIds.newParentId();
        String second = TraceIds.newParentId();

        assertThat(first).hasSize(16).matches("[0-9a-f]{16}");
        assertThat(second).isNotEqualTo(first);
    }

    @Test
    void validatesGeneratedTraceIds() {
        assertThat(TraceIds.isValid(TraceIds.newTraceId())).isTrue();
    }

    @Test
    void acceptsNonZeroIdWithLeadingZeros() {
        assertThat(TraceIds.isValid("00000000000000000000000000000001")).isTrue();
    }

    @Test
    void rejectsTraceIdsLongerThanThirtyTwoCharacters() {
        assertThat(TraceIds.isValid("4bf92f3577b34da6a3ce929d0e0e47361")).isFalse();
    }
}