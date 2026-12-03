package cn.tolim.brainid.communal.storage.contract;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

class StorageUploadRequestTest {

    @Test
    void rejectsBlankBucket() {
        assertThatThrownBy(() -> new StorageUploadRequest(
                " ",
                "key",
                "text/plain",
                new ByteArrayInputStream(new byte[0]),
                0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("bucket must not be blank");
    }

    @Test
    void rejectsNullContent() {
        assertThatThrownBy(() -> new StorageUploadRequest(
                "bucket",
                "key",
                "text/plain",
                null,
                0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("content must not be null");
    }

    @Test
    void rejectsNegativeSize() {
        assertThatThrownBy(() -> new StorageUploadRequest(
                "bucket",
                "key",
                "text/plain",
                new ByteArrayInputStream(new byte[0]),
                -1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("size must not be negative: -1");
    }
}
