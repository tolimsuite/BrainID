package cn.tolim.brainid.application.jwt;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import cn.tolim.brainid.application.jwt.converter.AppJwtConfigConverter;
import cn.tolim.brainid.communal.repository.app.AppAccessPolicyRepository;
import cn.tolim.brainid.communal.repository.app.AppAccountRepository;
import cn.tolim.brainid.communal.repository.app.AppCertRepository;
import cn.tolim.brainid.communal.repository.app.AppGroupAssociationRepository;
import cn.tolim.brainid.communal.repository.app.AppJwtConfigRepository;
import cn.tolim.brainid.communal.repository.app.AppRepository;
import java.util.Locale;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.i18n.LocaleContextHolder;

class JwtDescriptionLocalizationTest {

  @Test
  void returnsLocalizedDescription() {
    JwtStandardApplicationServiceImpl service =
        new JwtStandardApplicationServiceImpl(
            mock(AppJwtConfigRepository.class),
            mock(AppGroupAssociationRepository.class),
            mock(AppJwtConfigConverter.class),
            mock(AppCertRepository.class),
            mock(AppRepository.class),
            mock(AppAccountRepository.class),
            mock(AppAccessPolicyRepository.class));
    LocaleContextHolder.setLocale(Locale.ENGLISH);
    assertThat(service.getDescription()).contains("JWT (JSON Web Token)");
    LocaleContextHolder.setLocale(Locale.SIMPLIFIED_CHINESE);
    assertThat(service.getDescription()).contains("JWT（JSON Web Token）");
  }

  @AfterEach
  void resetLocale() {
    LocaleContextHolder.resetLocaleContext();
  }
}
