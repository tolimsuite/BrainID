package cn.tolim.brainid.synchronizer.endpoint;

import static cn.tolim.brainid.communal.constant.SynchronizerConstants.EVENT_RECEIVE_PATH;

import cn.tolim.brainid.communal.entity.identitysource.IdentitySourceEntity;
import cn.tolim.brainid.communal.repository.identitysource.IdentitySourceRepository;
import cn.tolim.brainid.identitysource.core.IdentitySource;
import cn.tolim.brainid.identitysource.core.IdentitySourceConfig;
import cn.tolim.brainid.support.exception.BrainIdException;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.trace.Trace;
import cn.tolim.brainid.synchronizer.configuration.IdentitySourceBeanUtils;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Optional;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationContext;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Slf4j
@RestController
@RequestMapping(EVENT_RECEIVE_PATH)
@SuppressWarnings("unchecked")
public class IdentitySourceEventReceiveEndpoint {

  @Trace
  @RequestMapping(value = "/{code}")
  public ResponseEntity<?> receive(
      HttpServletRequest request,
      @PathVariable String code,
      @RequestBody(required = false) String body) {
    Optional<IdentitySourceEntity> optional = identitySourceRepository.findByCode(code);
    if (optional.isEmpty()) {
      throw new BrainIdException(
          "identity_source_not_found",
          Messages.get("error.identity_source.not_found"),
          HttpStatus.NOT_FOUND);
    }
    IdentitySourceEntity entity = optional.get();
    if (!Boolean.TRUE.equals(entity.getEnabled())
        || !Boolean.TRUE.equals(entity.getConfigured())) {
      throw new BrainIdException(
          "identity_source_unavailable",
          Messages.get("error.synchronizer.event.source_unavailable"),
          HttpStatus.SERVICE_UNAVAILABLE);
    }
    String beanName = IdentitySourceBeanUtils.getSourceBeanName(entity.getId());
    IdentitySource<IdentitySourceConfig> identitySource =
        (IdentitySource<IdentitySourceConfig>) applicationContext.getBean(beanName);
    Object event = identitySource.event(request, body);
    return ResponseEntity.ok(event);
  }

  private final ApplicationContext applicationContext;

  private final IdentitySourceRepository identitySourceRepository;

  public IdentitySourceEventReceiveEndpoint(
      ApplicationContext applicationContext, IdentitySourceRepository identitySourceRepository) {
    this.applicationContext = applicationContext;
    this.identitySourceRepository = identitySourceRepository;
  }
}
