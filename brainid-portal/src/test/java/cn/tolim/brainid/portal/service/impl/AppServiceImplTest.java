package cn.tolim.brainid.portal.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import cn.tolim.brainid.application.core.ApplicationServiceLoader;
import cn.tolim.brainid.communal.entity.app.AppEntity;
import cn.tolim.brainid.communal.enums.app.AppProtocol;
import cn.tolim.brainid.communal.repository.account.OrganizationMemberRepository;
import cn.tolim.brainid.communal.repository.account.UserGroupMemberRepository;
import cn.tolim.brainid.communal.repository.app.AppGroupRepository;
import cn.tolim.brainid.communal.repository.app.AppRepository;
import cn.tolim.brainid.portal.converter.AppConverter;
import cn.tolim.brainid.portal.converter.AppGroupConverter;
import cn.tolim.brainid.portal.pojo.query.GetAppListQuery;
import cn.tolim.brainid.portal.pojo.result.GetAppListResult;
import cn.tolim.brainid.support.autoconfiguration.SupportProperties;
import cn.tolim.brainid.support.context.ApplicationContextHelp;
import cn.tolim.brainid.support.repository.page.domain.Page;
import cn.tolim.brainid.support.repository.page.domain.PageModel;
import cn.tolim.brainid.support.security.userdetails.Application;
import cn.tolim.brainid.support.security.userdetails.UserDetails;
import cn.tolim.brainid.support.security.userdetails.UserType;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationContext;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

class AppServiceImplTest {

  private final AppRepository appRepository = mock(AppRepository.class);
  private final AppConverter appConverter = new AppConverter();
  private final AppGroupRepository appGroupRepository = mock(AppGroupRepository.class);
  private final AppGroupConverter appGroupConverter = mock(AppGroupConverter.class);
  private final UserGroupMemberRepository userGroupMemberRepository =
      mock(UserGroupMemberRepository.class);
  private final OrganizationMemberRepository organizationMemberRepository =
      mock(OrganizationMemberRepository.class);

  private final AppServiceImpl service =
      new AppServiceImpl(
          appRepository,
          appConverter,
          appGroupRepository,
          appGroupConverter,
          userGroupMemberRepository,
          organizationMemberRepository);

  @BeforeEach
  void setUp() {
    ApplicationContext context = mock(ApplicationContext.class);
    when(context.getBean(ApplicationServiceLoader.class))
        .thenReturn(mock(ApplicationServiceLoader.class));
    SupportProperties supportProperties = new SupportProperties();
    supportProperties.getServer().setPortalPublicBaseUrl("https://portal.example.com");
    when(context.getBean(SupportProperties.class)).thenReturn(supportProperties);
    ApplicationContextHelp.setApplicationContext(context);
    authenticateWithApplications("app-1", "app-2", "app-3");
  }

  @AfterEach
  void clear() {
    SecurityContextHolder.clearContext();
    ApplicationContextHelp.setApplicationContext(null);
  }

  @Test
  void filtersByProtocolBeforePagingAndKeepsFilteredTotal() {
    when(appRepository.findByIdIn(anyList()))
        .thenReturn(
            List.of(
                app("app-1", AppProtocol.OIDC),
                app("app-2", AppProtocol.JWT),
                app("app-3", AppProtocol.OIDC)));
    GetAppListQuery query = new GetAppListQuery();
    query.setProtocol(AppProtocol.OIDC);
    PageModel page = new PageModel();
    page.setCurrent(1);
    page.setPageSize(1);

    Page<GetAppListResult> result = service.getAppList(query, page);

    assertThat(result.getPagination().getTotal()).isEqualTo(2L);
    assertThat(result.getPagination().getTotalPages()).isEqualTo(2);
    assertThat(result.getList()).extracting(GetAppListResult::getId).containsExactly("app-1");
  }

  @Test
  void returnsAllProtocolsWhenProtocolFilterIsAbsent() {
    when(appRepository.findByIdIn(anyList()))
        .thenReturn(
            List.of(
                app("app-1", AppProtocol.OIDC),
                app("app-2", AppProtocol.JWT),
                app("app-3", AppProtocol.CAS)));

    Page<GetAppListResult> result =
        service.getAppList(new GetAppListQuery(), new PageModel());

    assertThat(result.getPagination().getTotal()).isEqualTo(3L);
    assertThat(result.getList())
        .extracting(GetAppListResult::getId)
        .containsExactly("app-1", "app-2", "app-3");
  }

  private static AppEntity app(String id, AppProtocol protocol) {
    AppEntity app = new AppEntity();
    app.setId(id);
    app.setName(id);
    app.setCode(id);
    app.setProtocol(protocol);
    app.setIcon("https://example.com/icon.png");
    app.setInitLoginUrl("https://example.com/login");
    app.setRemark("description");
    return app;
  }

  private static void authenticateWithApplications(String... ids) {
    UserDetails principal =
        new UserDetails(
            "user-1",
            "alice",
            "",
            UserType.USER,
            true,
            true,
            true,
            true,
            List.of());
    principal.setApplications(
        List.of(ids).stream()
            .map(id -> new Application(id, id, id, List.of()))
            .toList());
    SecurityContextHolder.getContext()
        .setAuthentication(
            new UsernamePasswordAuthenticationToken(
                principal, null, principal.getAuthorities()));
  }
}
