package cn.tolim.brainid.communal.context.trace;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.util.Optional;

import org.junit.jupiter.api.Test;

class TraceparentTest {

    private static final String TRACE_ID = "4bf92f3577b34da6a3ce929d0e0e4736";
    private static final String PARENT_ID = "00f067aa0ba902b7";

    @Test
    void parsesHeader() {
        Optional<Traceparent> parsed = Traceparent.fromHeader("00-" + TRACE_ID + "-" + PARENT_ID + "-01");

        assertThat(parsed).contains(new Traceparent(TRACE_ID, PARENT_ID, true));
    }

    @Test
    void formatsHeader() {
        assertThat(new Traceparent(TRACE_ID, PARENT_ID, true).header())
                .isEqualTo("00-" + TRACE_ID + "-" + PARENT_ID + "-01");
        assertThat(new Traceparent(TRACE_ID, PARENT_ID, false).header())
                .isEqualTo("00-" + TRACE_ID + "-" + PARENT_ID + "-00");
    }

    @Test
    void rejectsUnknownVersionOrFlags() {
        assertThat(Traceparent.fromHeader("01-" + TRACE_ID + "-" + PARENT_ID + "-01")).isEmpty();
        assertThat(Traceparent.fromHeader("00-" + TRACE_ID + "-" + PARENT_ID + "-02")).isEmpty();
    }

    @Test
    void rejectsMalformedParts() {
        assertThat(Traceparent.fromHeader("00-" + TRACE_ID + "-01")).isEmpty();
        assertThat(Traceparent.fromHeader("00-" + "4BF92F3577B34DA6A3CE929D0E0E4736" + "-" + PARENT_ID + "-01")).isEmpty();
        assertThat(Traceparent.fromHeader("00-" + "00000000000000000000000000000000" + "-" + PARENT_ID + "-01")).isEmpty();
    }

    @Test
    void rejectsBlankHeader() {
        assertThat(Traceparent.fromHeader(null)).isEmpty();
        assertThat(Traceparent.fromHeader(" ")).isEmpty();
    }

    @Test
    void rejectsInvalidConstruction() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new Traceparent("xyz", PARENT_ID, true))
                .withMessage("traceId must be 32 lowercase hexadecimal characters: xyz");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new Traceparent(TRACE_ID, "zz", true))
                .withMessage("parentId must be 16 lowercase hexadecimal characters: zz");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new Traceparent(TRACE_ID, "0000000000000000", true))
                .withMessage("parentId must not be all zeros");
    }

    @Test
    void rejectsMissingPartsInConstructor() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new Traceparent(null, PARENT_ID, true))
                .withMessage("traceId must be 32 lowercase hexadecimal characters: null");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new Traceparent(TRACE_ID, null, true))
                .withMessage("parentId must be 16 lowercase hexadecimal characters: null");
    }

    @Test
    void rejectsHeaderWithExtraFields() {
        assertThat(Traceparent.fromHeader("00-" + TRACE_ID + "-" + PARENT_ID + "-01-extra")).isEmpty();
    }

    @Test
    void rejectsAllZeroParentIdInHeader() {
        assertThat(Traceparent.fromHeader("00-" + TRACE_ID + "-0000000000000000-01")).isEmpty();
    }

    @Test
    void parsesHeaderWithSurroundingWhitespace() {
        assertThat(Traceparent.fromHeader("  00-" + TRACE_ID + "-" + PARENT_ID + "-01  "))
                .contains(new Traceparent(TRACE_ID, PARENT_ID, true));
    }

    @Test
    void roundTripsFormattedHeader() {
        Traceparent sampled = new Traceparent(TRACE_ID, PARENT_ID, true);
        Traceparent unsampled = new Traceparent(TRACE_ID, PARENT_ID, false);

        assertThat(Traceparent.fromHeader(sampled.header())).contains(sampled);
        assertThat(Traceparent.fromHeader(unsampled.header())).contains(unsampled);
    }
}