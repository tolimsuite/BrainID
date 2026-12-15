package cn.tolim.brainid.protocol.cas;

import static org.assertj.core.api.Assertions.assertThat;

import cn.tolim.brainid.application.cas.model.CasProtocolConfig;
import cn.tolim.brainid.support.security.userdetails.UserDetails;
import java.time.Duration;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.authority.AuthorityUtils;

class InMemoryCasTicketServiceTest {

  private final InMemoryCasTicketService ticketService = new InMemoryCasTicketService();

  @Test
  void issuesAndConsumesTicketOnce() {
    CasProtocolConfig config = config("app-id");
    UserDetails user = user();

    String ticket = ticketService.issue(config, user, "https://app.example.com/cas");

    CasTicket validated =
        ticketService.validate(config, "https://app.example.com/cas", ticket);
    assertThat(validated).isNotNull();
    assertThat(validated.getUsername()).isEqualTo("alice");
    assertThat(ticketService.validate(config, "https://app.example.com/cas", ticket)).isNull();
  }

  @Test
  void rejectsTicketForDifferentService() {
    CasProtocolConfig config = config("app-id");
    UserDetails user = user();
    String ticket = ticketService.issue(config, user, "https://app.example.com/cas");

    assertThat(ticketService.validate(config, "https://evil.example.com/cas", ticket)).isNull();
  }

  @Test
  void rejectsTicketForDifferentApplication() {
    CasProtocolConfig config = config("app-id");
    UserDetails user = user();
    String ticket = ticketService.issue(config, user, "https://app.example.com/cas");

    assertThat(
            ticketService.validate(
                config("other-app"), "https://app.example.com/cas", ticket))
        .isNull();
  }

  private CasProtocolConfig config(String appId) {
    return CasProtocolConfig.builder()
        .appId(appId)
        .appName("App")
        .clientId("client-id")
        .clientSecret("client-secret")
        .appCode("app-code")
        .appTemplate("CAS")
        .serviceUrls(Set.of("https://app.example.com/cas"))
        .ticketTimeToLive(Duration.ofSeconds(60))
        .configured(true)
        .build();
  }

  private UserDetails user() {
    UserDetails user =
        new UserDetails(
            "user-id",
            "alice",
            "",
            null,
            true,
            true,
            true,
            true,
            AuthorityUtils.NO_AUTHORITIES);
    user.setEmail("alice@example.com");
    return user;
  }
}
