package cn.tolim.brainid.application.saml;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import cn.tolim.brainid.communal.repository.app.AppAccessPolicyRepository;
import cn.tolim.brainid.communal.repository.app.AppAccountRepository;
import cn.tolim.brainid.communal.repository.app.AppGroupAssociationRepository;
import cn.tolim.brainid.communal.repository.app.AppRepository;
import cn.tolim.brainid.application.saml.converter.AppSamlConfigConverter;
import cn.tolim.brainid.communal.repository.app.AppCertRepository;
import cn.tolim.brainid.communal.repository.app.AppSamlConfigRepository;
import org.junit.jupiter.api.Test;

class SamlStandardApplicationServiceImplTest {

  private final AppAccessPolicyRepository appAccessPolicyRepository =
      mock(AppAccessPolicyRepository.class);

  @Test
  void deletingAnApplicationRemovesItsAccessPolicies() {
    new SamlStandardApplicationServiceImpl(
        mock(AppSamlConfigRepository.class),
        mock(AppCertRepository.class),
        mock(AppGroupAssociationRepository.class),
        mock(AppAccountRepository.class),
        appAccessPolicyRepository,
        mock(AppRepository.class),
        mock(AppSamlConfigConverter.class))
        .delete("app-1");

    verify(appAccessPolicyRepository).deleteAllByAppId("app-1");
  }
}
