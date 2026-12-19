package cn.tolim.brainid.application.form;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import cn.tolim.brainid.application.form.converter.AppFormConfigConverter;
import cn.tolim.brainid.communal.repository.app.AppAccessPolicyRepository;
import cn.tolim.brainid.communal.repository.app.AppAccountRepository;
import cn.tolim.brainid.communal.repository.app.AppFormConfigRepository;
import cn.tolim.brainid.communal.repository.app.AppGroupAssociationRepository;
import cn.tolim.brainid.communal.repository.app.AppRepository;
import java.util.Locale;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.i18n.LocaleContextHolder;

class FormDescriptionLocalizationTest {

  @Test
  void returnsLocalizedDescription() {
    FormStandardApplicationServiceImpl service =
        new FormStandardApplicationServiceImpl(
            mock(AppAccountRepository.class),
            mock(AppGroupAssociationRepository.class),
            mock(AppFormConfigRepository.class),
            mock(AppRepository.class),
            mock(AppFormConfigConverter.class),
            mock(AppAccessPolicyRepository.class));
    LocaleContextHolder.setLocale(Locale.ENGLISH);
    assertThat(service.getDescription()).contains("Form fill");
    LocaleContextHolder.setLocale(Locale.SIMPLIFIED_CHINESE);
    assertThat(service.getDescription()).contains("表单代填");
  }

  @AfterEach
  void resetLocale() {
    LocaleContextHolder.resetLocaleContext();
  }
}
