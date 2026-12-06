package cn.tolim.brainid.communal.data.siem;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SiemSanitizerTest {

    @Test
    void masksSensitiveKeysRecursively() {
        String masked = SiemSanitizer.mask("""
                {"username":"alice","password":"hunter2",
                 "nested":{"clientSecret":"s3cret","enabled":true},
                 "items":[{"apiKey":"k-1"},{"note":"keep"}]}
                """);

        assertThat(masked)
                .contains("\"username\":\"alice\"")
                .contains("\"password\":\"***\"")
                .contains("\"clientSecret\":\"***\"")
                .contains("\"enabled\":true")
                .contains("\"apiKey\":\"***\"")
                .contains("\"note\":\"keep\"")
                .doesNotContain("hunter2", "s3cret", "k-1");
    }

    @Test
    void keepsNonSensitiveValuesAndNullAsIs() {
        String masked = SiemSanitizer.mask("{\"tokenCount\":3,\"note\":null}");

        assertThat(masked).isEqualTo("{\"tokenCount\":\"***\",\"note\":null}");
    }

    @Test
    void returnsAnEmptyObjectForAMissingPayload() {
        assertThat(SiemSanitizer.mask(null)).isEqualTo("{}");
        assertThat(SiemSanitizer.mask(" ")).isEqualTo("{}");
    }

    @Test
    void rejectsAPayloadThatIsNotJson() {
        assertThatThrownBy(() -> SiemSanitizer.mask("{broken"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("not valid JSON");
    }
}