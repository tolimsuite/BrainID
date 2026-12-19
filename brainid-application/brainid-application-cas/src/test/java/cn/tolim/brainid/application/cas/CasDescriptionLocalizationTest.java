package cn.tolim.brainid.application.cas;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import cn.tolim.brainid.application.cas.converter.AppCasConfigConverter;
import cn.tolim.brainid.communal.repository.app.AppAccessPolicyRepository;
import cn.tolim.brainid.communal.repository.app.AppAccountRepository;
import cn.tolim.brainid.communal.repository.app.AppCasConfigRepository;
import cn.tolim.brainid.communal.repository.app.AppGroupAssociationRepository;
import cn.tolim.brainid.communal.repository.app.AppRepository;
import java.util.Locale;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.i18n.LocaleContextHolder;

class CasDescriptionLocalizationTest {

  @Test
  void returnsLocalizedDescription() {
    CasStandardApplicationServiceImpl service =
        new CasStandardApplicationServiceImpl(
            mock(AppCasConfigRepository.class),
            mock(AppAccountRepository.class),
            mock(AppGroupAssociationRepository.class),
            mock(AppRepository.class),
            mock(AppCasConfigConverter.class),
            mock(AppAccessPolicyRepository.class));
    LocaleContextHolder.setLocale(Locale.ENGLISH);
    assertThat(service.getDescription()).contains("CAS (Central Authentication Service)");
    LocaleContextHolder.setLocale(Locale.SIMPLIFIED_CHINESE);
    assertThat(service.getDescription()).contains("CAS（Central Authentication Service）");
  }

  @AfterEach
  void resetLocale() {
    LocaleContextHolder.resetLocaleContext();
  }
}
