package cn.tolim.brainid.mgt.initializer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFileAttributeView;
import java.nio.file.attribute.PosixFilePermissions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DefaultAdministratorInitializerTest {

  @TempDir Path directory;

  @Test
  void writesInitialAdminPasswordWithOwnerOnlyPermissions() throws IOException {
    Path passwordFile = directory.resolve(".brainid/secrets/initialAdminPassword");

    DefaultAdministratorInitializer.writeInitialAdminPassword(passwordFile, "secret-value");

    assertThat(Files.readString(passwordFile)).isEqualTo("secret-value");
    assumeTrue(Files.getFileAttributeView(passwordFile, PosixFileAttributeView.class) != null);
    assertThat(Files.getPosixFilePermissions(passwordFile.getParent()))
        .isEqualTo(PosixFilePermissions.fromString("rwx------"));
    assertThat(Files.getPosixFilePermissions(passwordFile))
        .isEqualTo(PosixFilePermissions.fromString("rw-------"));
  }

  @Test
  void tightensPermissionsOfExistingPasswordFile() throws IOException {
    Path passwordFile = directory.resolve(".brainid/secrets/initialAdminPassword");
    Files.createDirectories(passwordFile.getParent());
    Files.writeString(passwordFile, "old");
    assumeTrue(Files.getFileAttributeView(passwordFile, PosixFileAttributeView.class) != null);

    DefaultAdministratorInitializer.writeInitialAdminPassword(passwordFile, "new");

    assertThat(Files.readString(passwordFile)).isEqualTo("new");
    assertThat(Files.getPosixFilePermissions(passwordFile))
        .isEqualTo(PosixFilePermissions.fromString("rw-------"));
  }
}
