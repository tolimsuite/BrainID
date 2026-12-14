package cn.tolim.brainid.synchronizer.endpoint;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import cn.tolim.brainid.communal.entity.identitysource.IdentitySourceEntity;
import cn.tolim.brainid.communal.repository.identitysource.IdentitySourceRepository;
import cn.tolim.brainid.identitysource.core.IdentitySource;
import cn.tolim.brainid.support.exception.BrainIdException;
import cn.tolim.brainid.synchronizer.configuration.IdentitySourceBeanUtils;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationContext;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

class IdentitySourceEventReceiveEndpointTest {

  private final ApplicationContext applicationContext = mock(ApplicationContext.class);
  private final IdentitySourceRepository repository = mock(IdentitySourceRepository.class);
  private final IdentitySourceEventReceiveEndpoint endpoint =
      new IdentitySourceEventReceiveEndpoint(applicationContext, repository);

  @Test
  void delegatesEventForEnabledSource() {
    IdentitySourceEntity entity = new IdentitySourceEntity();
    entity.setId("source-id");
    entity.setEnabled(true);
    entity.setConfigured(true);
    when(repository.findByCode("source-code")).thenReturn(Optional.of(entity));
    IdentitySource<?> identitySource = mock(IdentitySource.class);
    when(applicationContext.getBean(IdentitySourceBeanUtils.getSourceBeanName("source-id")))
        .thenReturn(identitySource);
    Object event = new Object();
    when(identitySource.event(null, "body")).thenReturn(event);

    ResponseEntity<?> response = endpoint.receive(null, "source-code", "body");

    assertThat(response.getBody()).isSameAs(event);
  }

  @Test
  void rejectsUnknownSource() {
    when(repository.findByCode("unknown")).thenReturn(Optional.empty());

    assertThatThrownBy(() -> endpoint.receive(null, "unknown", "body"))
        .isInstanceOfSatisfying(
            BrainIdException.class,
            exception -> assertThat(exception.getHttpStatus()).isEqualTo(HttpStatus.NOT_FOUND));
  }

  @Test
  void rejectsDisabledSource() {
    IdentitySourceEntity entity = new IdentitySourceEntity();
    entity.setId("source-id");
    entity.setEnabled(false);
    entity.setConfigured(true);
    when(repository.findByCode("source-code")).thenReturn(Optional.of(entity));

    assertThatThrownBy(() -> endpoint.receive(null, "source-code", "body"))
        .isInstanceOfSatisfying(
            BrainIdException.class,
            exception ->
                assertThat(exception.getHttpStatus()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE));
  }
}
