package cn.tolim.brainid.audit.endpoint;

import static org.assertj.core.api.Assertions.assertThat;

import cn.tolim.brainid.audit.endpoint.pojo.AuditListQuery;
import cn.tolim.brainid.support.repository.page.domain.PageModel;
import java.lang.reflect.Method;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.prepost.PreAuthorize;

class AuditEndpointAuthorizationTest {

  @Test
  void auditEndpointsRequireAdministratorAuthority() throws Exception {
    Method list = AuditEndpoint.class.getMethod("getAuditList", AuditListQuery.class, PageModel.class);
    Method dict = AuditEndpoint.class.getMethod("getAuditDict", String.class);

    assertThat(list.getAnnotation(PreAuthorize.class)).isNotNull();
    assertThat(list.getAnnotation(PreAuthorize.class).value()).contains("UserType).ADMIN");
    assertThat(dict.getAnnotation(PreAuthorize.class)).isNotNull();
    assertThat(dict.getAnnotation(PreAuthorize.class).value()).contains("UserType).ADMIN");
  }
}
