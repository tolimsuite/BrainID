package cn.tolim.brainid.mgt.service.app.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import cn.tolim.brainid.application.core.ApplicationServiceLoader;
import cn.tolim.brainid.communal.enums.app.OpenApiScope;
import cn.tolim.brainid.communal.entity.app.AppEntity;
import cn.tolim.brainid.communal.repository.app.AppGroupAssociationRepository;
import cn.tolim.brainid.communal.repository.app.AppRepository;
import cn.tolim.brainid.mgt.converter.app.AppConverter;
import cn.tolim.brainid.mgt.pojo.update.app.AppUpdateParam;
import cn.tolim.brainid.support.exception.BrainIdException;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

class AppServiceImplTest {

  private final AppRepository appRepository = mock(AppRepository.class);
  private final AppConverter appConverter = mock(AppConverter.class);
  private final AppGroupAssociationRepository appGroupAssociationRepository =
      mock(AppGroupAssociationRepository.class);
  private final AppServiceImpl service =
      new AppServiceImpl(
          mock(ApplicationServiceLoader.class),
          appRepository,
          appConverter,
          appGroupAssociationRepository);

  @Test
  void updatingAnAppWithoutGroupIdsLeavesItsGroupAssociationsUntouched() {
    AppEntity app = new AppEntity();
    app.setId("app-1");
    app.setName("old-name");
    when(appRepository.findById("app-1")).thenReturn(Optional.of(app));
    AppEntity update = new AppEntity();
    update.setId("app-1");
    update.setName("new-name");
    AppUpdateParam param = new AppUpdateParam();
    param.setId("app-1");
    param.setName("new-name");
    when(appConverter.appUpdateParamConverterToEntity(param)).thenReturn(update);

    assertThat(service.updateApp(param)).isTrue();

    assertThat(app.getName()).isEqualTo("new-name");
    verify(appRepository).save(app);
    verify(appGroupAssociationRepository, never()).save(any());
    verify(appGroupAssociationRepository, never()).deleteByGroupIdAndAppId(any(), any());
  }

  @Test
  void updateAppRejectsUnknownOpenApiScope() {
    AppEntity app = app("app-1");
    when(appRepository.findById("app-1")).thenReturn(Optional.of(app));
    AppUpdateParam param = new AppUpdateParam();
    param.setId("app-1");
    param.setName("new-name");
    param.setOpenApiScopes(Set.of("user:invalid"));

    assertThatThrownBy(() -> service.updateApp(param))
        .isInstanceOf(BrainIdException.class)
        .hasMessageContaining("user:invalid");
    verify(appRepository, never()).save(any());
  }

  @Test
  void updateAppSavesValidOpenApiScopesAndOrganizationIds() {
    AppEntity app = app("app-1");
    when(appRepository.findById("app-1")).thenReturn(Optional.of(app));
    AppEntity update = app("app-1");
    update.setOpenApiScopes(Set.of(OpenApiScope.USER_READ.getCode()));
    update.setOpenApiOrganizationIds(Set.of("org-1"));
    AppUpdateParam param = new AppUpdateParam();
    param.setId("app-1");
    param.setName("new-name");
    param.setOpenApiScopes(Set.of(OpenApiScope.USER_READ.getCode()));
    param.setOpenApiOrganizationIds(Set.of("org-1"));
    when(appConverter.appUpdateParamConverterToEntity(param)).thenReturn(update);

    assertThat(service.updateApp(param)).isTrue();

    assertThat(app.getOpenApiScopes()).containsExactly(OpenApiScope.USER_READ.getCode());
    assertThat(app.getOpenApiOrganizationIds()).containsExactly("org-1");
    verify(appRepository).save(app);
  }

  @Test
  void updateAppWithNullScopesKeepsExistingConfiguration() {
    AppEntity app = app("app-1");
    app.setOpenApiScopes(Set.of(OpenApiScope.USER_READ.getCode()));
    when(appRepository.findById("app-1")).thenReturn(Optional.of(app));
    AppEntity update = app("app-1");
    AppUpdateParam param = new AppUpdateParam();
    param.setId("app-1");
    param.setName("new-name");
    when(appConverter.appUpdateParamConverterToEntity(param)).thenReturn(update);

    assertThat(service.updateApp(param)).isTrue();

    assertThat(app.getOpenApiScopes()).containsExactly(OpenApiScope.USER_READ.getCode());
    verify(appRepository).save(app);
  }

  private static AppEntity app(String id) {
    AppEntity app = new AppEntity();
    app.setId(id);
    app.setName("old-name");
    return app;
  }
}
