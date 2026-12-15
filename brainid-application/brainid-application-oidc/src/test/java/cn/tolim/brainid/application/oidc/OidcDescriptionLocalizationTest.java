package cn.tolim.brainid.application.oidc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import cn.tolim.brainid.application.oidc.converter.AppOidcStandardConfigConverter;
import cn.tolim.brainid.communal.repository.app.AppAccessPolicyRepository;
import cn.tolim.brainid.communal.repository.app.AppAccountRepository;
import cn.tolim.brainid.communal.repository.app.AppCertRepository;
import cn.tolim.brainid.communal.repository.app.AppGroupAssociationRepository;
import cn.tolim.brainid.communal.repository.app.AppOidcConfigRepository;
import cn.tolim.brainid.communal.repository.app.AppRepository;
import java.util.Locale;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.i18n.LocaleContextHolder;

class OidcDescriptionLocalizationTest {

  @Test
  void returnsLocalizedDescription() {
    OidcStandardApplicationServiceImpl service =
        new OidcStandardApplicationServiceImpl(
            mock(AppCertRepository.class),
            mock(AppGroupAssociationRepository.class),
            mock(AppAccountRepository.class),
            mock(AppAccessPolicyRepository.class),
            mock(AppRepository.class),
            mock(AppOidcConfigRepository.class),
            mock(AppOidcStandardConfigConverter.class));
    LocaleContextHolder.setLocale(Locale.ENGLISH);
    assertThat(service.getDescription()).contains("OIDC (OpenID Connect)");
    LocaleContextHolder.setLocale(Locale.SIMPLIFIED_CHINESE);
    assertThat(service.getDescription()).contains("OIDC（OpenID Connect）");
  }

  @AfterEach
  void resetLocale() {
    LocaleContextHolder.resetLocaleContext();
  }
}
