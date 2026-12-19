package cn.tolim.brainid.core.web.frontend;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;

class FrontendResourceResolverTest {

  @TempDir Path directory;

  private final FrontendResourceResolver resolver = new FrontendResourceResolver();
  private FileSystemResource location;

  @BeforeEach
  void setUp() throws IOException {
    Files.writeString(directory.resolve("index.html"), "<html></html>");
    location = new FileSystemResource(directory + "/");
    resolver.setAllowedLocations(location);
  }

  @Test
  void servesExistingResource() throws IOException {
    Files.writeString(directory.resolve("umi.12345678.js"), "console.log('ok');");

    Resource resource = resolver.getResource("umi.12345678.js", location);

    assertThat(resource).isNotNull();
    assertThat(resource.getFilename()).isEqualTo("umi.12345678.js");
  }

  @Test
  void fallsBackToIndexForExtensionlessSpaRoute() throws IOException {
    Resource resource = resolver.getResource("account/profile", location);

    assertThat(resource).isNotNull();
    assertThat(resource.getFilename()).isEqualTo("index.html");
  }

  @Test
  void doesNotFallBackToIndexForMissingHashedAsset() throws IOException {
    assertThat(resolver.getResource("missing.12345678.js", location)).isNull();
  }

  @Test
  void doesNotFallBackToIndexForMissingFileWithExtension() throws IOException {
    assertThat(resolver.getResource("favicon.ico", location)).isNull();
  }
}
