package cn.tolim.brainid.application.jwt;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import cn.tolim.brainid.communal.repository.app.AppAccessPolicyRepository;
import cn.tolim.brainid.communal.repository.app.AppAccountRepository;
import cn.tolim.brainid.communal.repository.app.AppGroupAssociationRepository;
import cn.tolim.brainid.communal.repository.app.AppRepository;
import cn.tolim.brainid.application.jwt.converter.AppJwtConfigConverter;
import cn.tolim.brainid.communal.repository.app.AppCertRepository;
import cn.tolim.brainid.communal.repository.app.AppJwtConfigRepository;
import org.junit.jupiter.api.Test;

class JwtStandardApplicationServiceImplTest {

  private final AppAccessPolicyRepository appAccessPolicyRepository =
      mock(AppAccessPolicyRepository.class);

  @Test
  void deletingAnApplicationRemovesItsAccessPolicies() {
    new JwtStandardApplicationServiceImpl(
        mock(AppJwtConfigRepository.class),
        mock(AppGroupAssociationRepository.class),
        mock(AppJwtConfigConverter.class),
        mock(AppCertRepository.class),
        mock(AppRepository.class),
        mock(AppAccountRepository.class),
        appAccessPolicyRepository)
        .delete("app-1");

    verify(appAccessPolicyRepository).deleteAllByAppId("app-1");
  }
}
