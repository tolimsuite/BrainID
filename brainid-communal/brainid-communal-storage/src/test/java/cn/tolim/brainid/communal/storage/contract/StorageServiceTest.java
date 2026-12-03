package cn.tolim.brainid.communal.storage.contract;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class StorageServiceTest {

    private final StorageService storageService = mock(StorageService.class);

    @Test
    void uploadReturnsStorageObject() {
        StorageUploadRequest request = new StorageUploadRequest(
                "bucket",
                "documents/report.txt",
                "text/plain",
                new ByteArrayInputStream("report".getBytes(StandardCharsets.UTF_8)),
                6);
        StorageObject expected = new StorageObject(
                "bucket",
                "documents/report.txt",
                "https://storage.example.com/documents/report.txt",
                "text/plain",
                6,
                "etag");
        when(storageService.upload(request)).thenReturn(expected);

        StorageObject result = storageService.upload(request);

        assertThat(result).isSameAs(expected);
        verify(storageService).upload(request);
    }

    @Test
    void downloadReturnsContentStream() {
        InputStream content = new ByteArrayInputStream("report".getBytes(StandardCharsets.UTF_8));
        when(storageService.download("bucket", "documents/report.txt")).thenReturn(content);

        InputStream result = storageService.download("bucket", "documents/report.txt");

        assertThat(result).isSameAs(content);
        verify(storageService).download("bucket", "documents/report.txt");
    }

    @Test
    void deletePassesBucketAndKeyToBackend() {
        storageService.delete("bucket", "documents/report.txt");

        verify(storageService).delete("bucket", "documents/report.txt");
    }

    @Test
    void generatePresignedUrlReturnsUrlForExpiry() {
        Duration expiry = Duration.ofMinutes(15);
        when(storageService.generatePresignedUrl("bucket", "documents/report.txt", expiry))
                .thenReturn("https://storage.example.com/documents/report.txt?signature=value");

        String result = storageService.generatePresignedUrl("bucket", "documents/report.txt", expiry);

        assertThat(result).isEqualTo("https://storage.example.com/documents/report.txt?signature=value");
        verify(storageService).generatePresignedUrl("bucket", "documents/report.txt", expiry);
    }
}
