package cn.tolim.brainid.mgt.service.analysis.impl;

import cn.tolim.brainid.audit.enums.AuditTimeInterval;
import cn.tolim.brainid.audit.event.type.EventType;
import cn.tolim.brainid.audit.repository.result.AuditStatisticsResult;
import cn.tolim.brainid.audit.repository.result.AuthnQuantityResult;
import cn.tolim.brainid.audit.repository.result.AuthnZoneResult;
import cn.tolim.brainid.audit.search.AuditSearchService;
import cn.tolim.brainid.authentication.core.IdentityProviderType;
import cn.tolim.brainid.communal.entity.app.AppEntity;
import cn.tolim.brainid.communal.repository.account.UserRepository;
import cn.tolim.brainid.communal.repository.app.AppRepository;
import cn.tolim.brainid.communal.repository.authentication.IdentityProviderRepository;
import cn.tolim.brainid.mgt.pojo.query.analysis.AnalysisQuery;
import cn.tolim.brainid.mgt.pojo.result.analysis.AppVisitRankResult;
import cn.tolim.brainid.mgt.pojo.result.analysis.AuthnHotProviderResult;
import cn.tolim.brainid.mgt.pojo.result.analysis.OverviewResult;
import cn.tolim.brainid.mgt.service.analysis.AnalysisService;
import cn.tolim.brainid.support.i18n.Messages;
import com.google.common.collect.Lists;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
@Slf4j
@RequiredArgsConstructor
public class AnalysisServiceImpl implements AnalysisService {

  @Override
  public OverviewResult overview() {
    OverviewResult result = new OverviewResult();
    result.setAppCount(String.valueOf(appRepository.count()));
    result.setUserCount(String.valueOf(userRepository.count()));
    result.setIdpCount(String.valueOf(identityProviderRepository.count()));

    LocalDate today = LocalDate.now();
    result.setTodayAuthnCount(
        String.valueOf(
            auditSearchService.countByTypeAndTime(
                EventType.LOGIN_PORTAL, today.atStartOfDay(), today.atTime(LocalTime.MAX))));
    return result;
  }

  @Override
  public List<AuthnQuantityResult> authnQuantity(AnalysisQuery params) {
    LocalDateTime min = params.getStartTime();
    LocalDateTime max = params.getEndTime();
    return auditSearchService.authnQuantity(
        Lists.newArrayList(EventType.LOGIN_PORTAL, EventType.APP_SSO),
        min,
        max,
        AuditTimeInterval.valueOf(params.getTimeInterval().name()));
  }

  @Override
  public List<AppVisitRankResult> appVisitRank(AnalysisQuery params) {
    List<AppVisitRankResult> applicationVisitList = new ArrayList<>();
    List<AuditStatisticsResult> auditRankResults =
        auditSearchService.appVisitRank(
            EventType.APP_SSO, params.getStartTime(), params.getEndTime());
    List<String> appIds =
        auditRankResults.stream()
            .map(AuditStatisticsResult::getKey)
            .filter(StringUtils::hasText)
            .distinct()
            .toList();
    Map<String, String> appNames = new HashMap<>();
    for (AppEntity app : appRepository.findAllById(appIds)) {
      appNames.put(app.getId(), app.getName());
    }
    for (AuditStatisticsResult auditRankResult : auditRankResults) {
      applicationVisitList.add(
          new AppVisitRankResult(
              appNames.get(auditRankResult.getKey()), auditRankResult.getCount()));
    }
    return applicationVisitList;
  }

  @Override
  public List<AuthnHotProviderResult> authnHotProvider(AnalysisQuery params) {
    List<AuthnHotProviderResult> authTypeList = new ArrayList<>();
    List<AuditStatisticsResult> auditRankResults =
        auditSearchService.authnHotProvider(
            Lists.newArrayList(EventType.LOGIN_PORTAL, EventType.APP_SSO),
            params.getStartTime(),
            params.getEndTime());
    for (AuditStatisticsResult auditRankResult : auditRankResults) {

      if (Objects.nonNull(auditRankResult.getKey())) {
        String key = auditRankResult.getKey();
        String name;
        try {
          name = IdentityProviderType.getIdentityProviderType(key).name();
        } catch (IllegalArgumentException exception) {
          log.debug(Messages.get("log.mgt.analysis.unknown_provider_type", key));
          name = key;
        }
        authTypeList.add(new AuthnHotProviderResult(name, auditRankResult.getCount()));
      }
    }
    return authTypeList;
  }

  @Override
  public List<AuthnZoneResult> authnZone(AnalysisQuery params) {
    List<AuditStatisticsResult> auditStatisticsResults =
        auditSearchService.authnZone(
            Lists.newArrayList(EventType.LOGIN_PORTAL, EventType.APP_SSO),
            params.getStartTime(),
            params.getEndTime());
    return auditStatisticsResults.stream()
        .map(
            auditStatisticsResult ->
                new AuthnZoneResult(auditStatisticsResult.getKey(), auditStatisticsResult.getCount()))
        .toList();
  }

  private final AuditSearchService auditSearchService;

  private final AppRepository appRepository;

  private final IdentityProviderRepository identityProviderRepository;

  private final UserRepository userRepository;
}
