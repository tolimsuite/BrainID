package cn.tolim.brainid.application.form;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import cn.tolim.brainid.communal.repository.app.AppAccessPolicyRepository;
import cn.tolim.brainid.communal.repository.app.AppAccountRepository;
import cn.tolim.brainid.communal.repository.app.AppGroupAssociationRepository;
import cn.tolim.brainid.communal.repository.app.AppRepository;
import cn.tolim.brainid.application.form.converter.AppFormConfigConverter;
import cn.tolim.brainid.communal.repository.app.AppFormConfigRepository;
import org.junit.jupiter.api.Test;

class FormStandardApplicationServiceImplTest {

  private final AppAccessPolicyRepository appAccessPolicyRepository =
      mock(AppAccessPolicyRepository.class);

  @Test
  void deletingAnApplicationRemovesItsAccessPolicies() {
    new FormStandardApplicationServiceImpl(
        mock(AppAccountRepository.class),
        mock(AppGroupAssociationRepository.class),
        mock(AppFormConfigRepository.class),
        mock(AppRepository.class),
        mock(AppFormConfigConverter.class),
        appAccessPolicyRepository)
        .delete("app-1");

    verify(appAccessPolicyRepository).deleteAllByAppId("app-1");
  }
}
