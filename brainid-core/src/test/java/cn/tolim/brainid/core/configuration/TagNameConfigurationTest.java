package cn.tolim.brainid.core.configuration;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class TagNameConfigurationTest {

  @Test
  void convertsGeneratedHandlerTagsToSentenceCase() {
    assertThat(TagNameConfiguration.displayName("account-controller")).isEqualTo("Account");
    assertThat(TagNameConfiguration.displayName("current-session-status-endpoint"))
        .isEqualTo("Current session status");
    assertThat(TagNameConfiguration.displayName("current-user-endpoint")).isEqualTo("Current user");
    assertThat(TagNameConfiguration.displayName("identity-source-event-receive-endpoint"))
        .isEqualTo("Identity source event receive");
    assertThat(TagNameConfiguration.displayName("public-secret-endpoint")).isEqualTo("Public secret");
    assertThat(TagNameConfiguration.displayName("user-profile-controller"))
        .isEqualTo("User profile");
  }

  @Test
  void keepsExplicitTagsUntouched() {
    assertThat(TagNameConfiguration.displayName("App management")).isEqualTo("App management");
    assertThat(TagNameConfiguration.displayName("System audit")).isEqualTo("System audit");
  }
}
