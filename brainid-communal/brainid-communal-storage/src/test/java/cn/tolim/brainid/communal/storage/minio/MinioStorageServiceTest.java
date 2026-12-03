package cn.tolim.brainid.communal.storage.minio;

import cn.tolim.brainid.communal.storage.config.StorageProperties;
import cn.tolim.brainid.communal.storage.contract.StorageObject;
import cn.tolim.brainid.communal.storage.contract.StorageType;
import cn.tolim.brainid.communal.storage.contract.StorageUploadRequest;
import io.minio.*;
import io.minio.Http;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class MinioStorageServiceTest {

    private final MinioClient minioClient = mock(MinioClient.class);
    private final MinioStorageService storageService = new MinioStorageService(minioClient, properties());

    private static StorageProperties properties() {
        StorageProperties properties = new StorageProperties();
        properties.setType(StorageType.MINIO);
        properties.setEndpoint("http://localhost:9000");
        properties.setAccessKey("access-key");
        properties.setSecretKey("secret-key");
        properties.setBucket("bucket");
        return properties;
    }

    @Test
    void uploadReturnsStorageObject() throws Exception {
        byte[] bytes = "hello".getBytes(StandardCharsets.UTF_8);
        StorageUploadRequest request = new StorageUploadRequest(
                "bucket",
                "folder/file.txt",
                "text/plain",
                new ByteArrayInputStream(bytes),
                bytes.length);
        ObjectWriteResponse response = mock(ObjectWriteResponse.class);
        when(response.etag()).thenReturn("etag");
        when(minioClient.putObject(any(PutObjectArgs.class))).thenReturn(response);

        StorageObject object = storageService.upload(request);

        ArgumentCaptor<PutObjectArgs> args = ArgumentCaptor.forClass(PutObjectArgs.class);
        verify(minioClient).putObject(args.capture());
        assertThat(args.getValue().bucket()).isEqualTo("bucket");
        assertThat(args.getValue().object()).isEqualTo("folder/file.txt");
        assertThat(args.getValue().objectSize()).isEqualTo(bytes.length);
        assertThat(args.getValue().contentType().toString()).isEqualTo("text/plain");
        assertThat(object.url()).isEqualTo("http://localhost:9000/bucket/folder/file.txt");
        assertThat(object.etag()).isEqualTo("etag");
    }

    @Test
    void downloadReturnsObjectStream() throws Exception {
        GetObjectResponse response = mock(GetObjectResponse.class);
        when(minioClient.getObject(any(GetObjectArgs.class))).thenReturn(response);

        InputStream result = storageService.download("bucket", "folder/file.txt");

        assertThat(result).isSameAs(response);
    }

    @Test
    void deleteRemovesObject() throws Exception {
        storageService.delete("bucket", "folder/file.txt");

        ArgumentCaptor<RemoveObjectArgs> args = ArgumentCaptor.forClass(RemoveObjectArgs.class);
        verify(minioClient).removeObject(args.capture());
        assertThat(args.getValue().bucket()).isEqualTo("bucket");
        assertThat(args.getValue().object()).isEqualTo("folder/file.txt");
    }

    @Test
    void presignedUrlUsesGetMethodAndExpiry() throws Exception {
        when(minioClient.getPresignedObjectUrl(any(GetPresignedObjectUrlArgs.class)))
                .thenReturn("http://localhost:9000/bucket/folder/file.txt?signature=value");

        String url = storageService.generatePresignedUrl("bucket", "folder/file.txt", Duration.ofMinutes(10));

        ArgumentCaptor<GetPresignedObjectUrlArgs> args = ArgumentCaptor.forClass(GetPresignedObjectUrlArgs.class);
        verify(minioClient).getPresignedObjectUrl(args.capture());
        assertThat(args.getValue().bucket()).isEqualTo("bucket");
        assertThat(args.getValue().object()).isEqualTo("folder/file.txt");
        assertThat(args.getValue().method()).isEqualTo(Http.Method.GET);
        assertThat(args.getValue().expiry()).isEqualTo(600);
        assertThat(url).isEqualTo("http://localhost:9000/bucket/folder/file.txt?signature=value");
    }
}
