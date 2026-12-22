package cn.tolim.brainid.mgt.service.authn.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import cn.tolim.brainid.communal.entity.authn.AuthenticationPolicyEntity;
import cn.tolim.brainid.communal.entity.authn.AuthenticationPolicyRegionEntity;
import cn.tolim.brainid.communal.entity.authn.AuthenticationPolicySubjectEntity;
import cn.tolim.brainid.communal.enums.authn.AuthenticationPolicyEffect;
import cn.tolim.brainid.communal.enums.authn.AuthenticationPolicyRegionScope;
import cn.tolim.brainid.communal.enums.authn.AuthenticationPolicySubjectType;
import cn.tolim.brainid.communal.enums.authn.AuthenticationPolicyTimeScope;
import cn.tolim.brainid.communal.enums.authn.AuthenticationPolicyUserScope;
import cn.tolim.brainid.communal.repository.authn.AuthenticationPolicyRegionRepository;
import cn.tolim.brainid.communal.repository.authn.AuthenticationPolicyRepository;
import cn.tolim.brainid.communal.repository.authn.AuthenticationPolicySubjectRepository;
import cn.tolim.brainid.mgt.pojo.save.authn.AuthenticationPolicySaveParam;
import cn.tolim.brainid.mgt.pojo.save.authn.AuthenticationPolicySubjectParam;
import cn.tolim.brainid.mgt.service.authn.AuthenticationPolicyRegionCatalog;
import cn.tolim.brainid.support.exception.BrainIdException;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;

class AuthenticationPolicyServiceImplTest {

  private final AuthenticationPolicyRepository policyRepository =
      mock(AuthenticationPolicyRepository.class);
  private final AuthenticationPolicySubjectRepository subjectRepository =
      mock(AuthenticationPolicySubjectRepository.class);
  private final AuthenticationPolicyRegionRepository regionRepository =
      mock(AuthenticationPolicyRegionRepository.class);
  private final AuthenticationPolicyRegionCatalog regionCatalog =
      mock(AuthenticationPolicyRegionCatalog.class);

  private final AuthenticationPolicyServiceImpl service =
      new AuthenticationPolicyServiceImpl(
          policyRepository, subjectRepository, regionRepository, regionCatalog);

  @BeforeEach
  void setUp() {
    when(regionCatalog.contains(anyString())).thenReturn(true);
    doAnswer(
            invocation -> {
              AuthenticationPolicyEntity entity = invocation.getArgument(0);
              entity.setId("policy-1");
              return entity;
            })
        .when(policyRepository)
        .save(any(AuthenticationPolicyEntity.class));
  }

  @Test
  void persistsIncludedAndExcludedSubjectsAndRegionsWhenCreatingAPolicy() {
    AuthenticationPolicySaveParam param = validParam();
    param.setUserScope(AuthenticationPolicyUserScope.CUSTOM);
    AuthenticationPolicySubjectParam included = new AuthenticationPolicySubjectParam();
    included.setSubjectType(AuthenticationPolicySubjectType.USER_GROUP);
    included.setSubjectId("group-1");
    param.setSubjects(List.of(included));
    param.setExcludedUserIds(List.of("user-excluded"));
    param.setRegionScope(AuthenticationPolicyRegionScope.INSIDE);
    param.setRegionCodes(List.of("220000"));

    String id = service.createPolicy(param);

    assertThat(id).isEqualTo("policy-1");
    @SuppressWarnings("unchecked")
    ArgumentCaptor<List<AuthenticationPolicySubjectEntity>> subjectCaptor =
        ArgumentCaptor.forClass(List.class);
    verify(subjectRepository).saveAll(subjectCaptor.capture());
    assertThat(subjectCaptor.getValue())
        .extracting(
            AuthenticationPolicySubjectEntity::getSubjectId,
            AuthenticationPolicySubjectEntity::getExcluded)
        .containsExactlyInAnyOrder(
            org.assertj.core.groups.Tuple.tuple("group-1", false),
            org.assertj.core.groups.Tuple.tuple("user-excluded", true));
    ArgumentCaptor<List<AuthenticationPolicyRegionEntity>> regionCaptor =
        (ArgumentCaptor) ArgumentCaptor.forClass(List.class);
    verify(regionRepository).saveAll(regionCaptor.capture());
    assertThat(regionCaptor.getValue())
        .extracting(AuthenticationPolicyRegionEntity::getRegionCode)
        .containsExactly("220000");
  }

  @Test
  void rejectsACustomUserScopeWithoutAnySubject() {
    AuthenticationPolicySaveParam param = validParam();
    param.setUserScope(AuthenticationPolicyUserScope.CUSTOM);
    param.setSubjects(List.of());

    assertThatThrownBy(() -> service.createPolicy(param))
        .isInstanceOf(BrainIdException.class)
        .extracting(exception -> ((BrainIdException) exception).getHttpStatus())
        .isEqualTo(HttpStatus.BAD_REQUEST);
    verify(policyRepository, never()).save(any());
  }

  @Test
  void rejectsAnInvalidCustomTimeRangeAndAnUnknownRegion() {
    AuthenticationPolicySaveParam invalidTime = validParam();
    invalidTime.setTimeScope(AuthenticationPolicyTimeScope.CUSTOM);
    invalidTime.setStartTime(Instant.parse("2026-01-02T00:00:00Z"));
    invalidTime.setEndTime(Instant.parse("2026-01-01T00:00:00Z"));
    assertThatThrownBy(() -> service.createPolicy(invalidTime))
        .isInstanceOf(BrainIdException.class);

    AuthenticationPolicySaveParam unknownRegion = validParam();
    unknownRegion.setRegionScope(AuthenticationPolicyRegionScope.OUTSIDE);
    unknownRegion.setRegionCodes(List.of("999999"));
    when(regionCatalog.contains("999999")).thenReturn(false);
    assertThatThrownBy(() -> service.createPolicy(unknownRegion))
        .isInstanceOf(BrainIdException.class);
  }

  @Test
  void rejectsMfaOnADenyPolicy() {
    AuthenticationPolicySaveParam param = validParam();
    param.setEffect(AuthenticationPolicyEffect.DENY);
    param.setRequireMfa(true);

    assertThatThrownBy(() -> service.createPolicy(param))
        .isInstanceOf(BrainIdException.class);
  }

  @Test
  void reportsNotFoundWhenUpdatingAnUnknownPolicy() {
    when(policyRepository.findById("missing")).thenReturn(java.util.Optional.empty());

    assertThatThrownBy(() -> service.updatePolicyStatus("missing", true))
        .isInstanceOf(BrainIdException.class)
        .extracting(exception -> ((BrainIdException) exception).getHttpStatus())
        .isEqualTo(HttpStatus.NOT_FOUND);
  }

  private AuthenticationPolicySaveParam validParam() {
    AuthenticationPolicySaveParam param = new AuthenticationPolicySaveParam();
    param.setName("策略一");
    param.setDescription("说明");
    param.setPriority(100);
    param.setEffect(AuthenticationPolicyEffect.ALLOW);
    param.setUserScope(AuthenticationPolicyUserScope.ALL_USERS);
    param.setSubjects(List.of());
    param.setExcludedUserIds(List.of());
    param.setTimeScope(AuthenticationPolicyTimeScope.UNLIMITED);
    param.setRegionScope(AuthenticationPolicyRegionScope.UNLIMITED);
    param.setRegionCodes(List.of());
    param.setRequireMfa(false);
    return param;
  }
}
