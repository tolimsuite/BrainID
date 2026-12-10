package cn.tolim.brainid.mgt.service.analysis.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import cn.tolim.brainid.audit.repository.result.AuditStatisticsResult;
import cn.tolim.brainid.audit.search.AuditSearchService;
import cn.tolim.brainid.communal.repository.account.UserRepository;
import cn.tolim.brainid.communal.repository.app.AppRepository;
import cn.tolim.brainid.communal.repository.authentication.IdentityProviderRepository;
import cn.tolim.brainid.mgt.pojo.query.analysis.AnalysisQuery;
import cn.tolim.brainid.mgt.pojo.result.analysis.AuthnHotProviderResult;
import java.util.List;
import org.junit.jupiter.api.Test;

class AnalysisServiceImplTest {

  private final AuditSearchService auditSearchService = mock(AuditSearchService.class);

  private final AnalysisServiceImpl service =
      new AnalysisServiceImpl(
          auditSearchService,
          mock(AppRepository.class),
          mock(IdentityProviderRepository.class),
          mock(UserRepository.class));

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
