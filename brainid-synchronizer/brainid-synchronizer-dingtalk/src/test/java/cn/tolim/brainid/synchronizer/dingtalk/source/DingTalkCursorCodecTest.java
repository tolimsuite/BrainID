package cn.tolim.brainid.synchronizer.dingtalk.source;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import cn.tolim.brainid.synchronizer.dingtalk.error.DingTalkCursorException;
import org.junit.jupiter.api.Test;

class DingTalkCursorCodecTest {

    private final DingTalkCursorCodec codec = new DingTalkCursorCodec();

    @Test
    void roundTripsCursor() {
        DingTalkSyncCursor cursor = new DingTalkSyncCursor("run-1", 3, 42L);

        String encoded = codec.encode(cursor);

        assertThat(codec.decode(encoded)).isEqualTo(cursor);
    }

    @Test
    void producesBase64UrlWithoutPadding() {
        String encoded = codec.encode(new DingTalkSyncCursor("run-1", 0, 0));

        assertThat(encoded).matches("[A-Za-z0-9_-]+");
    }

    @Test
    void rejectsUnsupportedVersion() {
        String encoded = encode("{\"v\":2,\"run\":\"run-1\",\"d\":0,\"c\":0}");

        assertThatThrownBy(() -> codec.decode(encoded))
                .isInstanceOf(DingTalkCursorException.class)
                .hasMessageContaining("version 2 is not supported");
    }

    @Test
    void rejectsInvalidBase64Url() {
        assertThatThrownBy(() -> codec.decode("!!!"))
                .isInstanceOf(DingTalkCursorException.class)
                .hasMessageContaining("not valid base64url");
    }

    @Test
    void rejectsInvalidJson() {
        String encoded = encode("not-json");

        assertThatThrownBy(() -> codec.decode(encoded))
                .isInstanceOf(DingTalkCursorException.class)
                .hasMessageContaining("not valid JSON");
    }

    @Test
    void rejectsMissingField() {
        String encoded = encode("{\"v\":1,\"run\":\"run-1\",\"d\":0}");

        assertThatThrownBy(() -> codec.decode(encoded))
                .isInstanceOf(DingTalkCursorException.class)
                .hasMessageContaining("is missing c");
    }

    @Test
    void rejectsNegativeField() {
        String encoded = encode("{\"v\":1,\"run\":\"run-1\",\"d\":-1,\"c\":0}");

        assertThatThrownBy(() -> codec.decode(encoded))
                .isInstanceOf(DingTalkCursorException.class)
                .hasMessageContaining("d must not be negative");
    }

    @Test
    void rejectsBlankRunId() {
        String encoded = encode("{\"v\":1,\"run\":\" \",\"d\":0,\"c\":0}");

        assertThatThrownBy(() -> codec.decode(encoded))
                .isInstanceOf(DingTalkCursorException.class)
                .hasMessageContaining("run must be non-blank text");
    }

    @Test
    void rejectsNonIntegerField() {
        String encoded = encode("{\"v\":1,\"run\":\"run-1\",\"d\":\"zero\",\"c\":0}");

        assertThatThrownBy(() -> codec.decode(encoded))
                .isInstanceOf(DingTalkCursorException.class)
                .hasMessageContaining("d is not an integer");
    }

    private static String encode(String json) {
        return Base64.getUrlEncoder().withoutPadding()
                .encodeToString(json.getBytes(StandardCharsets.UTF_8));
    }
}