package cn.tolim.brainid.communal.storage.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import cn.tolim.brainid.communal.storage.Storage;
import cn.tolim.brainid.communal.storage.StorageProviderException;
import cn.tolim.brainid.support.i18n.Messages;
import jakarta.servlet.MultipartConfigElement;
import java.io.InputStream;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;

class StorageFileEndpointTest {

  private final Storage storage = mock(Storage.class);

  private final StorageFileEndpoint endpoint =
      new StorageFileEndpoint(storage, mock(MultipartConfigElement.class));

  @Test
  void uploadsAllowedImagesThroughTheStorage() throws Exception {
    when(storage.upload(anyString(), any(InputStream.class))).thenReturn("https://cdn/logo.png");
    MockMultipartFile file =
        new MockMultipartFile("file", "logo.png", "image/png", new byte[] {1, 2, 3});

    var result = endpoint.uploadFile(file);

    assertThat(result.getResult()).isEqualTo("https://cdn/logo.png");
    verify(storage).upload(anyString(), any(InputStream.class));
  }

  @Test
  void rejectsUnsupportedContentTypesWithABadRequest() {
    MockMultipartFile file =
        new MockMultipartFile("file", "notes.txt", "text/plain", new byte[] {1});

    assertThatThrownBy(() -> endpoint.uploadFile(file))
        .isInstanceOfSatisfying(
            StorageProviderException.class,
            exception -> {
              assertThat(exception.getHttpStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
              assertThat(exception.getMessage())
                  .isEqualTo(Messages.get("error.communal.storage.file.unsupported_type"));
            });
    verifyNoInteractions(storage);
  }

  @Test
  void returnsTheDownloadUrlFromTheStorage() {
    when(storage.download("logos/logo.png")).thenReturn("https://cdn/logo.png");

    var result = endpoint.getUrl("logos/logo.png");

    assertThat(result.getResult()).isEqualTo("https://cdn/logo.png");
    verify(storage).download(eq("logos/logo.png"));
  }
}
