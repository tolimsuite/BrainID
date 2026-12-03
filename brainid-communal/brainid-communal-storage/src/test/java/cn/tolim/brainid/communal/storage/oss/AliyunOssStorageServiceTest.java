package cn.tolim.brainid.communal.storage.oss;

import cn.tolim.brainid.communal.storage.config.StorageProperties;
import cn.tolim.brainid.communal.storage.contract.StorageObject;
import cn.tolim.brainid.communal.storage.contract.StorageType;
import cn.tolim.brainid.communal.storage.contract.StorageUploadRequest;
import com.aliyun.oss.HttpMethod;
import com.aliyun.oss.OSS;
import com.aliyun.oss.model.GeneratePresignedUrlRequest;
import com.aliyun.oss.model.OSSObject;
import com.aliyun.oss.model.ObjectMetadata;
import com.aliyun.oss.model.PutObjectResult;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Date;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class AliyunOssStorageServiceTest {

    private final OSS ossClient = mock(OSS.class);
    private final AliyunOssStorageService storageService = new AliyunOssStorageService(ossClient, properties());

    private static StorageProperties properties() {
        StorageProperties properties = new StorageProperties();
        properties.setType(StorageType.OSS);
        properties.setEndpoint("https://oss-cn-hangzhou.aliyuncs.com");
        properties.setAccessKey("access-key");
        properties.setSecretKey("secret-key");
        properties.setBucket("bucket");
        return properties;
    }

    @Test
    void uploadSendsMetadataAndReturnsStorageObject() {
        byte[] bytes = "hello".getBytes(StandardCharsets.UTF_8);
        StorageUploadRequest request = new StorageUploadRequest(
                "bucket",
                "folder/file.txt",
                "text/plain",
                new ByteArrayInputStream(bytes),
                bytes.length);
        PutObjectResult putResult = mock(PutObjectResult.class);
        when(putResult.getETag()).thenReturn("etag");
        when(ossClient.putObject(eq("bucket"), eq("folder/file.txt"), same(request.content()), any(ObjectMetadata.class)))
                .thenReturn(putResult);

        StorageObject object = storageService.upload(request);

        ArgumentCaptor<ObjectMetadata> metadata = ArgumentCaptor.forClass(ObjectMetadata.class);
        verify(ossClient).putObject(eq("bucket"), eq("folder/file.txt"), same(request.content()), metadata.capture());
        assertThat(metadata.getValue().getContentLength()).isEqualTo(bytes.length);
        assertThat(metadata.getValue().getContentType()).isEqualTo("text/plain");
        assertThat(object.url()).isEqualTo("https://bucket.oss-cn-hangzhou.aliyuncs.com/folder/file.txt");
        assertThat(object.etag()).isEqualTo("etag");
    }

    @Test
    void downloadReturnsObjectContent() {
        InputStream content = new ByteArrayInputStream("hello".getBytes(StandardCharsets.UTF_8));
        OSSObject ossObject = mock(OSSObject.class);
        when(ossClient.getObject("bucket", "folder/file.txt")).thenReturn(ossObject);
        when(ossObject.getObjectContent()).thenReturn(content);

        InputStream result = storageService.download("bucket", "folder/file.txt");

        assertThat(result).isSameAs(content);
    }

    @Test
    void deleteRemovesObject() {
        storageService.delete("bucket", "folder/file.txt");

        verify(ossClient).deleteObject("bucket", "folder/file.txt");
    }

    @Test
    void presignedUrlUsesGetMethodAndExpiry() throws Exception {
        when(ossClient.generatePresignedUrl(any(GeneratePresignedUrlRequest.class)))
                .thenReturn(URI.create("https://bucket.oss-cn-hangzhou.aliyuncs.com/folder/file.txt?signature=value").toURL());

        String url = storageService.generatePresignedUrl("bucket", "folder/file.txt", Duration.ofMinutes(10));

        ArgumentCaptor<GeneratePresignedUrlRequest> request = ArgumentCaptor.forClass(GeneratePresignedUrlRequest.class);
        verify(ossClient).generatePresignedUrl(request.capture());
        assertThat(request.getValue().getBucketName()).isEqualTo("bucket");
        assertThat(request.getValue().getKey()).isEqualTo("folder/file.txt");
        assertThat(request.getValue().getMethod()).isEqualTo(HttpMethod.GET);
        assertThat(request.getValue().getExpiration()).isAfter(new Date());
        assertThat(url).isEqualTo("https://bucket.oss-cn-hangzhou.aliyuncs.com/folder/file.txt?signature=value");
    }
}
