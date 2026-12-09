package cn.tolim.brainid.synchronizer.endpoint;

import static cn.tolim.brainid.communal.constant.SynchronizerConstants.EVENT_RECEIVE_PATH;

import cn.tolim.brainid.communal.entity.identitysource.IdentitySourceEntity;
import cn.tolim.brainid.communal.repository.identitysource.IdentitySourceRepository;
import cn.tolim.brainid.identitysource.core.IdentitySource;
import cn.tolim.brainid.identitysource.core.IdentitySourceConfig;
import cn.tolim.brainid.support.trace.Trace;
import cn.tolim.brainid.synchronizer.configuration.IdentitySourceBeanUtils;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Optional;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationContext;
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
    if (optional.isPresent()) {
      IdentitySourceEntity entity = optional.get();

      if (entity.getEnabled() && entity.getConfigured()) {
        String beanName = IdentitySourceBeanUtils.getSourceBeanName(optional.get().getId());
        IdentitySource<IdentitySourceConfig> identitySource =
            (IdentitySource<IdentitySourceConfig>) applicationContext.getBean(beanName);
        Object event = identitySource.event(request, body);
        return ResponseEntity.ok(event);
      }
    }
    return ResponseEntity.ok().build();
  }

  private final ApplicationContext applicationContext;

  private final IdentitySourceRepository identitySourceRepository;

  public IdentitySourceEventReceiveEndpoint(
      ApplicationContext applicationContext, IdentitySourceRepository identitySourceRepository) {
    this.applicationContext = applicationContext;
    this.identitySourceRepository = identitySourceRepository;
  }
}
