package cn.tolim.brainid.application.cas;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import cn.tolim.brainid.communal.repository.app.AppAccessPolicyRepository;
import cn.tolim.brainid.communal.repository.app.AppAccountRepository;
import cn.tolim.brainid.communal.repository.app.AppGroupAssociationRepository;
import cn.tolim.brainid.communal.repository.app.AppRepository;
import cn.tolim.brainid.application.cas.converter.AppCasConfigConverter;
import cn.tolim.brainid.communal.repository.app.AppCasConfigRepository;
import org.junit.jupiter.api.Test;

class CasStandardApplicationServiceImplTest {

  private final AppAccessPolicyRepository appAccessPolicyRepository =
      mock(AppAccessPolicyRepository.class);

  @Test
  void deletingAnApplicationRemovesItsAccessPolicies() {
    new CasStandardApplicationServiceImpl(
        mock(AppCasConfigRepository.class),
        mock(AppAccountRepository.class),
        mock(AppGroupAssociationRepository.class),
        mock(AppRepository.class),
        mock(AppCasConfigConverter.class),
        appAccessPolicyRepository)
        .delete("app-1");

    verify(appAccessPolicyRepository).deleteAllByAppId("app-1");
  }
}
