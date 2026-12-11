package cn.tolim.brainid.mgt.authentication;

import static org.assertj.core.api.Assertions.assertThatCode;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.authentication.event.LogoutSuccessEvent;

class MgtLogoutSuccessEventListenerTest {

  @Test
  void ignoresLogoutEventsWithoutALocalPrincipal() {
    UsernamePasswordAuthenticationToken authentication =
        UsernamePasswordAuthenticationToken.authenticated("logout-token", null, List.of());

    assertThatCode(
            () ->
                new MgtLogoutSuccessEventListener()
                    .onApplicationEvent(new LogoutSuccessEvent(authentication)))
        .doesNotThrowAnyException();
  }
}
