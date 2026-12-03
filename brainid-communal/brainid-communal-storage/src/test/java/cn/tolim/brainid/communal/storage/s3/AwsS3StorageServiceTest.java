package cn.tolim.brainid.communal.storage.s3;

import cn.tolim.brainid.communal.storage.contract.StorageObject;
import cn.tolim.brainid.communal.storage.contract.StorageUploadRequest;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Utilities;
import software.amazon.awssdk.services.s3.model.*;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;
import software.amazon.awssdk.services.s3.presigner.model.PresignedGetObjectRequest;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class AwsS3StorageServiceTest {

    private final S3Client s3Client = mock(S3Client.class);
    private final S3Presigner s3Presigner = mock(S3Presigner.class);
    private final AwsS3StorageService storageService = new AwsS3StorageService(s3Client, s3Presigner);

    @Test
    void uploadReturnsStorageObject() {
        byte[] bytes = "hello".getBytes(StandardCharsets.UTF_8);
        StorageUploadRequest request = new StorageUploadRequest(
                "bucket",
                "folder/file.txt",
                "text/plain",
                new ByteArrayInputStream(bytes),
                bytes.length);
        when(s3Client.putObject(any(PutObjectRequest.class), any(RequestBody.class)))
                .thenReturn(PutObjectResponse.builder().eTag("etag").build());
        when(s3Client.utilities()).thenReturn(S3Utilities.builder().region(Region.US_EAST_1).build());

        StorageObject object = storageService.upload(request);

        ArgumentCaptor<PutObjectRequest> putRequest = ArgumentCaptor.forClass(PutObjectRequest.class);
        verify(s3Client).putObject(putRequest.capture(), any(RequestBody.class));
        assertThat(putRequest.getValue().bucket()).isEqualTo("bucket");
        assertThat(putRequest.getValue().key()).isEqualTo("folder/file.txt");
        assertThat(putRequest.getValue().contentType()).isEqualTo("text/plain");
        assertThat(object.url()).contains("bucket").contains("folder/file.txt");
        assertThat(object.etag()).isEqualTo("etag");
    }

    @Test
    void downloadReturnsObjectStream() {
        GetObjectResponse response = GetObjectResponse.builder().build();
        ResponseInputStream<GetObjectResponse> stream = new ResponseInputStream<>(
                response,
                new ByteArrayInputStream("hello".getBytes(StandardCharsets.UTF_8)));
        when(s3Client.getObject(any(GetObjectRequest.class))).thenReturn(stream);

        InputStream result = storageService.download("bucket", "folder/file.txt");

        assertThat(result).isSameAs(stream);
    }

    @Test
    void deleteRemovesObject() {
        storageService.delete("bucket", "folder/file.txt");

        ArgumentCaptor<DeleteObjectRequest> request = ArgumentCaptor.forClass(DeleteObjectRequest.class);
        verify(s3Client).deleteObject(request.capture());
        assertThat(request.getValue().bucket()).isEqualTo("bucket");
        assertThat(request.getValue().key()).isEqualTo("folder/file.txt");
    }

    @Test
    void presignedUrlUsesRequestedExpiry() throws Exception {
        PresignedGetObjectRequest presigned = mock(PresignedGetObjectRequest.class);
        when(presigned.url()).thenReturn(URI.create("https://bucket.s3.amazonaws.com/folder/file.txt?signature=value").toURL());
        when(s3Presigner.presignGetObject(any(GetObjectPresignRequest.class))).thenReturn(presigned);

        String url = storageService.generatePresignedUrl("bucket", "folder/file.txt", Duration.ofMinutes(15));

        ArgumentCaptor<GetObjectPresignRequest> request = ArgumentCaptor.forClass(GetObjectPresignRequest.class);
        verify(s3Presigner).presignGetObject(request.capture());
        assertThat(request.getValue().signatureDuration()).isEqualTo(Duration.ofMinutes(15));
        assertThat(request.getValue().getObjectRequest().bucket()).isEqualTo("bucket");
        assertThat(request.getValue().getObjectRequest().key()).isEqualTo("folder/file.txt");
        assertThat(url).isEqualTo("https://bucket.s3.amazonaws.com/folder/file.txt?signature=value");
    }
}
