package cn.tolim.brainid.mgt.service.analysis.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import cn.tolim.brainid.audit.repository.result.AuditStatisticsResult;
import cn.tolim.brainid.audit.search.AuditSearchService;
import cn.tolim.brainid.communal.entity.app.AppEntity;
import cn.tolim.brainid.communal.repository.account.UserRepository;
import cn.tolim.brainid.communal.repository.app.AppRepository;
import cn.tolim.brainid.communal.repository.authentication.IdentityProviderRepository;
import cn.tolim.brainid.mgt.pojo.query.analysis.AnalysisQuery;
import cn.tolim.brainid.mgt.pojo.result.analysis.AuthnHotProviderResult;
import java.util.List;
import static org.mockito.ArgumentMatchers.anyIterable;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import org.junit.jupiter.api.Test;

class AnalysisServiceImplTest {

  private final AuditSearchService auditSearchService = mock(AuditSearchService.class);
  private final AppRepository appRepository = mock(AppRepository.class);

  private final AnalysisServiceImpl service =
      new AnalysisServiceImpl(
          auditSearchService,
          appRepository,
          mock(IdentityProviderRepository.class),
          mock(UserRepository.class));

  @Test
  void loadsVisitRankAppNamesInOneBatch() {
    when(auditSearchService.appVisitRank(any(), any(), any()))
        .thenReturn(
            List.of(
                new AuditStatisticsResult("app-1", 3L),
                new AuditStatisticsResult("app-2", 1L),
                new AuditStatisticsResult(null, 1L)));
    AppEntity first = new AppEntity();
    first.setId("app-1");
    first.setName("Portal");
    AppEntity second = new AppEntity();
    second.setId("app-2");
    second.setName("Console");
    when(appRepository.findAllById(anyIterable())).thenReturn(List.of(first, second));

    var results = service.appVisitRank(new AnalysisQuery());

    assertThat(results)
        .extracting("name", "count")
        .containsExactly(tuple("Portal", 3L), tuple("Console", 1L), tuple(null, 1L));
    verify(appRepository, times(1)).findAllById(anyIterable());
    verify(appRepository, never()).findById(any());
  }

  @Test
  void labelsKnownAndUnknownAuthenticationProviders() {
    when(auditSearchService.authnHotProvider(any(), any(), any()))
        .thenReturn(
            List.of(
                new AuditStatisticsResult("username_password", 3L),
                new AuditStatisticsResult("custom_provider", 1L)));

    List<AuthnHotProviderResult> results = service.authnHotProvider(new AnalysisQuery());

    assertThat(results)
        .extracting(AuthnHotProviderResult::getName)
        .containsExactly("Account password", "custom_provider");
  }
}