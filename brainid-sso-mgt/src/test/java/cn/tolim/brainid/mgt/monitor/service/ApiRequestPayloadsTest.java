package cn.tolim.brainid.mgt.monitor.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ApiRequestPayloadsTest {

    @Test
    void masksSensitiveRequestFieldsIncludingVerificationCodes() {
        String masked = ApiRequestPayloads.request(
                "{\"loginName\":\"admin\",\"password\":\"secret\",\"code\":\"123456\","
                        + "\"nested\":{\"refresh_token\":\"refresh\"}}");

        assertThat(masked)
                .contains("\"password\":\"***\"")
                .contains("\"code\":\"***\"")
                .contains("\"refresh_token\":\"***\"")
                .doesNotContain("secret")
                .doesNotContain("123456")
                .doesNotContain("refresh\"");
    }

    @Test
    void masksSensitiveResponseFieldsButKeepsBusinessCodes() {
        String masked = ApiRequestPayloads.response(
                "{\"code\":200,\"msg\":\"ok\",\"data\":{\"accessToken\":\"access\","
                        + "\"items\":[{\"secret\":\"value\"}]}}");

        assertThat(masked)
                .contains("\"code\":200")
                .contains("\"accessToken\":\"***\"")
                .contains("\"secret\":\"***\"")
                .doesNotContain("access\"")
                .doesNotContain("value");
    }

    @Test
    void masksFormEncodedSecrets() {
        String masked = ApiRequestPayloads.request("username=admin&password=secret&token=abc");

        assertThat(masked).isEqualTo("username=admin&password=***&token=***");
    }

    @Test
    void truncatesLongBodies() {
        String masked = ApiRequestPayloads.response("{\"data\":\"" + "x".repeat(2000) + "\"}");

        assertThat(masked).hasSize(1025).endsWith("…");
    }

    @Test
    void returnsNullForBlankBodies() {
        assertThat(ApiRequestPayloads.request(" ")).isNull();
        assertThat(ApiRequestPayloads.response(null)).isNull();
    }
}