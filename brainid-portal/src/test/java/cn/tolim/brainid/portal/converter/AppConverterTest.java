package cn.tolim.brainid.portal.converter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import cn.tolim.brainid.application.core.ApplicationServiceLoader;
import cn.tolim.brainid.communal.entity.app.AppEntity;
import cn.tolim.brainid.portal.pojo.result.GetAppListResult;
import cn.tolim.brainid.support.context.ApplicationContextHelp;
import cn.tolim.brainid.support.repository.page.domain.Page;
import cn.tolim.brainid.support.repository.page.domain.PageModel;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationContext;

class AppConverterTest {

  private final AppConverter converter = new AppConverter();

  @BeforeEach
  void setUpApplicationContext() {
    ApplicationContext context = mock(ApplicationContext.class);
    when(context.getBean(ApplicationServiceLoader.class))
        .thenReturn(mock(ApplicationServiceLoader.class));
    ApplicationContextHelp.setApplicationContext(context);
  }

  @AfterEach
  void clearApplicationContext() {
    ApplicationContextHelp.setApplicationContext(null);
  }

  @Test
  void appListPageBeyondDataReturnsEmptyList() {
    PageModel page = new PageModel();
    page.setCurrent(2);
    page.setPageSize(10);

    Page<GetAppListResult> result =
        converter.toAppListPage(List.of(app("app-1"), app("app-2")), page);

    assertThat(result.getList()).isEmpty();
    assertThat(result.getPagination().getTotal()).isEqualTo(2L);
    assertThat(result.getPagination().getTotalPages()).isEqualTo(1);
    assertThat(result.getPagination().getCurrent()).isEqualTo(2);
  }

  @Test
  void appListPageReturnsRequestedSliceWithOneBasedCurrent() {
    PageModel page = new PageModel();
    page.setCurrent(2);
    page.setPageSize(1);

    Page<GetAppListResult> result =
        converter.toAppListPage(List.of(app("app-1"), app("app-2")), page);

    assertThat(result.getList()).extracting(GetAppListResult::getId).containsExactly("app-2");
    assertThat(result.getPagination().getCurrent()).isEqualTo(2);
  }

  @Test
  void appListFirstPageIsCurrentOne() {
    PageModel page = new PageModel();

    Page<GetAppListResult> result =
        converter.toAppListPage(List.of(app("app-1"), app("app-2")), page);

    assertThat(result.getList()).extracting(GetAppListResult::getId)
        .containsExactly("app-1", "app-2");
    assertThat(result.getPagination().getCurrent()).isEqualTo(1);
  }

  private static AppEntity app(String id) {
    AppEntity app = new AppEntity();
    app.setId(id);
    app.setName(id);
    app.setCode(id);
    app.setIcon("https://example.com/icon.png");
    app.setInitLoginUrl("https://example.com/login");
    app.setRemark("description");
    return app;
  }
}
