package cn.tolim.brainid.auth.authentication;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import cn.tolim.brainid.communal.entity.account.UserGroupMemberEntity;
import cn.tolim.brainid.communal.entity.authn.AuthenticationPolicyEntity;
import cn.tolim.brainid.communal.entity.authn.AuthenticationPolicyRegionEntity;
import cn.tolim.brainid.communal.entity.authn.AuthenticationPolicySubjectEntity;
import cn.tolim.brainid.communal.enums.authn.AuthenticationPolicyEffect;
import cn.tolim.brainid.communal.enums.authn.AuthenticationPolicyRegionScope;
import cn.tolim.brainid.communal.enums.authn.AuthenticationPolicySubjectType;
import cn.tolim.brainid.communal.enums.authn.AuthenticationPolicyTimeScope;
import cn.tolim.brainid.communal.enums.authn.AuthenticationPolicyUserScope;
import cn.tolim.brainid.communal.repository.account.OrganizationRepository;
import cn.tolim.brainid.communal.repository.account.UserGroupMemberRepository;
import cn.tolim.brainid.communal.repository.authn.AuthenticationPolicyRegionRepository;
import cn.tolim.brainid.communal.repository.authn.AuthenticationPolicyRepository;
import cn.tolim.brainid.communal.repository.authn.AuthenticationPolicySubjectRepository;
import cn.tolim.brainid.support.geo.GeoLocation;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class AuthenticationPolicyEvaluatorTest {

  private final AuthenticationPolicyRepository policyRepository =
      mock(AuthenticationPolicyRepository.class);
  private final AuthenticationPolicySubjectRepository subjectRepository =
      mock(AuthenticationPolicySubjectRepository.class);
  private final AuthenticationPolicyRegionRepository regionRepository =
      mock(AuthenticationPolicyRegionRepository.class);
  private final UserGroupMemberRepository userGroupMemberRepository =
      mock(UserGroupMemberRepository.class);
  private final OrganizationRepository organizationRepository = mock(OrganizationRepository.class);

  private final AuthenticationPolicyEvaluator evaluator =
      new AuthenticationPolicyEvaluator(
          policyRepository,
          subjectRepository,
          regionRepository,
          userGroupMemberRepository,
          organizationRepository);

  private static final Instant NOW = Instant.parse("2026-01-01T12:00:00Z");

  @BeforeEach
  void setUp() {
    when(subjectRepository.findAllByPolicyIdIn(anyList())).thenReturn(List.of());
    when(regionRepository.findAllByPolicyIdIn(anyList())).thenReturn(List.of());
  }

  @Test
  void allowsLoginWhenNoEnabledPolicyExists() {
    when(policyRepository.findByEnabledIsTrueOrderByPriorityAscCreateTimeAsc())
        .thenReturn(List.of());

    AuthenticationPolicyDecision decision = evaluator.evaluate("user-1", location("110000"), NOW);

    assertThat(decision.allowed()).isTrue();
    assertThat(decision.mfaRequired()).isFalse();
    assertThat(decision.matchedPolicyId()).isNull();
    verify(subjectRepository, never()).findAllByPolicyIdIn(anyList());
  }

  @Test
  void usesTheFirstMatchingPolicyByPriority() {
    AuthenticationPolicyEntity deny = policy("deny-policy", AuthenticationPolicyEffect.DENY);
    AuthenticationPolicyEntity allow = policy("allow-policy", AuthenticationPolicyEffect.ALLOW);
    when(policyRepository.findByEnabledIsTrueOrderByPriorityAscCreateTimeAsc())
        .thenReturn(List.of(deny, allow));

    AuthenticationPolicyDecision decision = evaluator.evaluate("user-1", location("110000"), NOW);

    assertThat(decision.allowed()).isFalse();
    assertThat(decision.matchedPolicyId()).isEqualTo("deny-policy");
  }

  @Test
  void skipsAPolicyForAnExcludedUserAndFallsThrough() {
    AuthenticationPolicyEntity deny = policy("deny-policy", AuthenticationPolicyEffect.DENY);
    AuthenticationPolicyEntity allowWithMfa =
        policy("allow-mfa", AuthenticationPolicyEffect.ALLOW);
    allowWithMfa.setRequireMfa(true);
    when(policyRepository.findByEnabledIsTrueOrderByPriorityAscCreateTimeAsc())
        .thenReturn(List.of(deny, allowWithMfa));
    when(subjectRepository.findAllByPolicyIdIn(anyList()))
        .thenReturn(List.of(excludedUser("deny-policy", "user-1")));

    AuthenticationPolicyDecision decision = evaluator.evaluate("user-1", location("110000"), NOW);

    assertThat(decision.allowed()).isTrue();
    assertThat(decision.mfaRequired()).isTrue();
    assertThat(decision.matchedPolicyId()).isEqualTo("allow-mfa");
  }

  @Test
  void matchesCustomUserScopeThroughUserGroupMembership() {
    AuthenticationPolicyEntity policy = policy("group-mfa", AuthenticationPolicyEffect.ALLOW);
    policy.setUserScope(AuthenticationPolicyUserScope.CUSTOM);
    policy.setRequireMfa(true);
    when(policyRepository.findByEnabledIsTrueOrderByPriorityAscCreateTimeAsc())
        .thenReturn(List.of(policy));
    when(subjectRepository.findAllByPolicyIdIn(anyList()))
        .thenReturn(List.of(subject("group-mfa", AuthenticationPolicySubjectType.USER_GROUP, "g1")));
    when(userGroupMemberRepository.findByUserId("user-1"))
        .thenReturn(List.of(new UserGroupMemberEntity().setGroupId("g1").setUserId("user-1")));

    AuthenticationPolicyDecision decision = evaluator.evaluate("user-1", location("110000"), NOW);

    assertThat(decision.allowed()).isTrue();
    assertThat(decision.mfaRequired()).isTrue();
  }

  @Test
  void matchesAnOrganizationPolicyIncludingDescendantsThroughTheRepositoryQuery() {
    AuthenticationPolicyEntity policy = policy("org-deny", AuthenticationPolicyEffect.DENY);
    policy.setUserScope(AuthenticationPolicyUserScope.CUSTOM);
    when(policyRepository.findByEnabledIsTrueOrderByPriorityAscCreateTimeAsc())
        .thenReturn(List.of(policy));
    when(subjectRepository.findAllByPolicyIdIn(anyList()))
        .thenReturn(
            List.of(subject("org-deny", AuthenticationPolicySubjectType.ORGANIZATION, "org-1")));
    when(organizationRepository.getOrgMemberList("org-1")).thenReturn(List.of("user-1"));

    AuthenticationPolicyDecision decision = evaluator.evaluate("user-1", location("110000"), NOW);

    assertThat(decision.allowed()).isFalse();
    assertThat(decision.matchedPolicyId()).isEqualTo("org-deny");
  }

  @Test
  void onlyAppliesACustomTimeRangeWithinItsInclusiveStartAndExclusiveEnd() {
    AuthenticationPolicyEntity policy = policy("time-mfa", AuthenticationPolicyEffect.ALLOW);
    policy.setTimeScope(AuthenticationPolicyTimeScope.CUSTOM);
    policy.setStartTime(Instant.parse("2026-01-01T00:00:00Z"));
    policy.setEndTime(Instant.parse("2026-01-02T00:00:00Z"));
    policy.setRequireMfa(true);
    when(policyRepository.findByEnabledIsTrueOrderByPriorityAscCreateTimeAsc())
        .thenReturn(List.of(policy));

    assertThat(evaluator.evaluate("user-1", location("110000"), NOW).mfaRequired()).isTrue();
    assertThat(
            evaluator
                .evaluate("user-1", location("110000"), Instant.parse("2026-01-02T00:00:00Z"))
                .mfaRequired())
        .isFalse();
  }

  @Test
  void appliesInsideAndOutsideRegionConditionsAndFailsClosedWhenLocationIsUnknown() {
    AuthenticationPolicyEntity policy = policy("region-mfa", AuthenticationPolicyEffect.ALLOW);
    policy.setRegionScope(AuthenticationPolicyRegionScope.INSIDE);
    policy.setRequireMfa(true);
    when(policyRepository.findByEnabledIsTrueOrderByPriorityAscCreateTimeAsc())
        .thenReturn(List.of(policy));
    when(regionRepository.findAllByPolicyIdIn(anyList()))
        .thenReturn(List.of(region("region-mfa", "220000")));

    assertThat(evaluator.evaluate("user-1", location("220000"), NOW).mfaRequired()).isTrue();
    assertThat(evaluator.evaluate("user-1", location("110000"), NOW).mfaRequired()).isFalse();
    assertThat(evaluator.evaluate("user-1", null, NOW).mfaRequired()).isFalse();

    policy.setRegionScope(AuthenticationPolicyRegionScope.OUTSIDE);
    assertThat(evaluator.evaluate("user-1", location("110000"), NOW).mfaRequired()).isTrue();
    assertThat(evaluator.evaluate("user-1", location("220000"), NOW).mfaRequired()).isFalse();
    assertThat(evaluator.evaluate("user-1", null, NOW).mfaRequired()).isFalse();
  }

  private AuthenticationPolicyEntity policy(String id, AuthenticationPolicyEffect effect) {
    AuthenticationPolicyEntity policy = new AuthenticationPolicyEntity();
    policy.setId(id);
    return policy
        .setEffect(effect)
        .setUserScope(AuthenticationPolicyUserScope.ALL_USERS)
        .setTimeScope(AuthenticationPolicyTimeScope.UNLIMITED)
        .setRegionScope(AuthenticationPolicyRegionScope.UNLIMITED)
        .setRequireMfa(false)
        .setPriority(1);
  }

  private AuthenticationPolicySubjectEntity excludedUser(String policyId, String userId) {
    AuthenticationPolicySubjectEntity subject =
        subject(policyId, AuthenticationPolicySubjectType.USER, userId);
    subject.setExcluded(true);
    return subject;
  }

  private AuthenticationPolicySubjectEntity subject(
      String policyId, AuthenticationPolicySubjectType type, String id) {
    return new AuthenticationPolicySubjectEntity()
        .setPolicyId(policyId)
        .setSubjectType(type)
        .setSubjectId(id)
        .setExcluded(false);
  }

  private AuthenticationPolicyRegionEntity region(String policyId, String code) {
    return new AuthenticationPolicyRegionEntity().setPolicyId(policyId).setRegionCode(code);
  }

  private GeoLocation location(String provinceCode) {
    return GeoLocation.builder().ip("1.2.3.4").provinceCode(provinceCode).build();
  }
}
