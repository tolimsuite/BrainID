package cn.tolim.brainid.communal.data.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import org.junit.jupiter.api.Test;

class DataPropertiesTest {

    @Test
    void acceptsLowestNodeId() {
        DataProperties properties = new DataProperties(0, false);

        assertThat(properties.nodeId()).isZero();
    }

    @Test
    void acceptsHighestNodeId() {
        DataProperties properties = new DataProperties(1023, false);

        assertThat(properties.nodeId()).isEqualTo(1023);
    }

    @Test
    void rejectsNodeIdBelowRange() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new DataProperties(-1, false))
                .withMessage("brainid.data.nodeId must be between 0 and 1023: -1");
    }

    @Test
    void rejectsNodeIdAboveRange() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new DataProperties(1024, false))
                .withMessage("brainid.data.nodeId must be between 0 and 1023: 1024");
    }

    @Test
    void disablesSqlLoggingByDefault() {
        DataProperties properties = new DataProperties(7, false);

        assertThat(properties.sqlLogging()).isFalse();
    }
}