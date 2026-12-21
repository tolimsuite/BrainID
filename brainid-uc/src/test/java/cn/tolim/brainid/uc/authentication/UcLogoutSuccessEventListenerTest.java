package cn.tolim.brainid.uc.authentication;

import static org.assertj.core.api.Assertions.assertThatCode;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.authentication.event.LogoutSuccessEvent;

class UcLogoutSuccessEventListenerTest {

  @Test
  void ignoresLogoutEventsWithoutALocalPrincipal() {
    UsernamePasswordAuthenticationToken authentication =
        UsernamePasswordAuthenticationToken.authenticated("logout-token", null, List.of());

    assertThatCode(
            () ->
                new UcLogoutSuccessEventListener()
                    .onApplicationEvent(new LogoutSuccessEvent(authentication)))
        .doesNotThrowAnyException();
  }
}
