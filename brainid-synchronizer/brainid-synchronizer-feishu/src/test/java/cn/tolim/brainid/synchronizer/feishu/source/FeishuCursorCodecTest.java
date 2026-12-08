package cn.tolim.brainid.synchronizer.feishu.source;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import cn.tolim.brainid.synchronizer.feishu.error.FeishuCursorException;
import org.junit.jupiter.api.Test;

class FeishuCursorCodecTest {

    private final FeishuCursorCodec codec = new FeishuCursorCodec();

    @Test
    void roundTripsACursorWithAPageToken() {
        FeishuSyncCursor cursor = new FeishuSyncCursor("run-1", 2, "token-1");

        assertThat(codec.decode(codec.encode(cursor))).isEqualTo(cursor);
    }

    @Test
    void roundTripsACursorWithoutAPageToken() {
        FeishuSyncCursor cursor = new FeishuSyncCursor("run-1", 0, null);

        assertThat(codec.decode(codec.encode(cursor))).isEqualTo(cursor);
    }

    @Test
    void producesBase64UrlWithoutPadding() {
        String encoded = codec.encode(new FeishuSyncCursor("run-1", 0, null));

        assertThat(encoded).matches("[A-Za-z0-9_-]+");
    }

    @Test
    void rejectsUnsupportedVersion() {
        String encoded = encode("{\"v\":2,\"run\":\"run-1\",\"d\":0}");

        assertThatThrownBy(() -> codec.decode(encoded))
                .isInstanceOf(FeishuCursorException.class)
                .hasMessageContaining("version 2 is not supported");
    }

    @Test
    void rejectsInvalidBase64Url() {
        assertThatThrownBy(() -> codec.decode("!!!"))
                .isInstanceOf(FeishuCursorException.class)
                .hasMessageContaining("not valid base64url");
    }

    @Test
    void rejectsInvalidJson() {
        String encoded = encode("not-json");

        assertThatThrownBy(() -> codec.decode(encoded))
                .isInstanceOf(FeishuCursorException.class)
                .hasMessageContaining("not valid JSON");
    }

    @Test
    void rejectsMissingRunId() {
        String encoded = encode("{\"v\":1,\"d\":0}");

        assertThatThrownBy(() -> codec.decode(encoded))
                .isInstanceOf(FeishuCursorException.class)
                .hasMessageContaining("run must be non-blank text");
    }

    @Test
    void rejectsNegativeDepartmentIndex() {
        String encoded = encode("{\"v\":1,\"run\":\"run-1\",\"d\":-1}");

        assertThatThrownBy(() -> codec.decode(encoded))
                .isInstanceOf(FeishuCursorException.class)
                .hasMessageContaining("d is out of range");
    }

    @Test
    void rejectsNonIntegerDepartmentIndex() {
        String encoded = encode("{\"v\":1,\"run\":\"run-1\",\"d\":\"zero\"}");

        assertThatThrownBy(() -> codec.decode(encoded))
                .isInstanceOf(FeishuCursorException.class)
                .hasMessageContaining("d is not an integer");
    }

    @Test
    void rejectsBlankRunId() {
        String encoded = encode("{\"v\":1,\"run\":\" \",\"d\":0}");

        assertThatThrownBy(() -> codec.decode(encoded))
                .isInstanceOf(FeishuCursorException.class)
                .hasMessageContaining("run must be non-blank text");
    }

    @Test
    void rejectsBlankPageToken() {
        String encoded = encode("{\"v\":1,\"run\":\"run-1\",\"d\":0,\"t\":\"\"}");

        assertThatThrownBy(() -> codec.decode(encoded))
                .isInstanceOf(FeishuCursorException.class)
                .hasMessageContaining("t must be non-blank text");
    }

    private static String encode(String json) {
        return Base64.getUrlEncoder().withoutPadding()
                .encodeToString(json.getBytes(StandardCharsets.UTF_8));
    }
}