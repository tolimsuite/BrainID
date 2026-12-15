package cn.tolim.brainid.application.saml;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import cn.tolim.brainid.application.saml.converter.AppSamlConfigConverter;
import cn.tolim.brainid.communal.repository.app.AppAccessPolicyRepository;
import cn.tolim.brainid.communal.repository.app.AppAccountRepository;
import cn.tolim.brainid.communal.repository.app.AppCertRepository;
import cn.tolim.brainid.communal.repository.app.AppGroupAssociationRepository;
import cn.tolim.brainid.communal.repository.app.AppRepository;
import cn.tolim.brainid.communal.repository.app.AppSamlConfigRepository;
import java.util.Locale;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.i18n.LocaleContextHolder;

class SamlDescriptionLocalizationTest {

  @Test
  void returnsLocalizedDescription() {
    SamlStandardApplicationServiceImpl service =
        new SamlStandardApplicationServiceImpl(
            mock(AppSamlConfigRepository.class),
            mock(AppCertRepository.class),
            mock(AppGroupAssociationRepository.class),
            mock(AppAccountRepository.class),
            mock(AppAccessPolicyRepository.class),
            mock(AppRepository.class),
            mock(AppSamlConfigConverter.class));
    LocaleContextHolder.setLocale(Locale.ENGLISH);
    assertThat(service.getDescription()).contains("SAML 2.0");
    LocaleContextHolder.setLocale(Locale.SIMPLIFIED_CHINESE);
    assertThat(service.getDescription()).contains("SAML 2.0 是一种基于 XML 的单点登录标准");
  }

  @AfterEach
  void resetLocale() {
    LocaleContextHolder.resetLocaleContext();
  }
}
