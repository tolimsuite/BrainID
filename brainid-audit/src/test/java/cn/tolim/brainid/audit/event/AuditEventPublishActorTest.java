package cn.tolim.brainid.audit.event;

import static org.assertj.core.api.Assertions.assertThat;

import cn.tolim.brainid.audit.entity.Actor;
import cn.tolim.brainid.support.security.userdetails.UserType;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

class AuditEventPublishActorTest {

  @AfterEach
  void clearSecurityContext() {
    SecurityContextHolder.clearContext();
  }

  @Test
  void buildsActorForAuthenticationWithoutWebAuthenticationDetails() {
    SecurityContextHolder.getContext()
        .setAuthentication(
            UsernamePasswordAuthenticationToken.authenticated("client-id", null, List.of()));

    Actor actor = AuditEventPublish.getActor();

    assertThat(actor.getId()).isEqualTo("client-id");
    assertThat(actor.getType()).isEqualTo(UserType.USER);
    assertThat(actor.getAuthType()).isNull();
  }
}
