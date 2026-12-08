package cn.tolim.brainid.communal.logger.keys;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class MdcKeysTest {

    @Test
    void exposesStandardKeys() {
        assertThat(MdcKeys.TRACE_ID).isEqualTo("traceId");
        assertThat(MdcKeys.CLIENT_IP).isEqualTo("clientIp");
        assertThat(MdcKeys.SUBJECT_ID).isEqualTo("subjectId");
        assertThat(MdcKeys.TENANT_ID).isEqualTo("tenantId");
    }
}