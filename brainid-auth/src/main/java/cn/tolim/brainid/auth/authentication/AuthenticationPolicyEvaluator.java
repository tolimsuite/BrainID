package cn.tolim.brainid.auth.authentication;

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
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
public class AuthenticationPolicyEvaluator {

  public AuthenticationPolicyDecision evaluate(
      String userId, GeoLocation geoLocation, Instant now) {
    List<AuthenticationPolicyEntity> policies =
        authenticationPolicyRepository.findByEnabledIsTrueOrderByPriorityAscCreateTimeAsc();
    if (policies.isEmpty()) {
      return AuthenticationPolicyDecision.allow();
    }
    List<String> policyIds = policies.stream().map(AuthenticationPolicyEntity::getId).toList();
    Map<String, List<AuthenticationPolicySubjectEntity>> subjectsByPolicy =
        authenticationPolicySubjectRepository.findAllByPolicyIdIn(policyIds).stream()
            .collect(Collectors.groupingBy(AuthenticationPolicySubjectEntity::getPolicyId));
    Map<String, List<AuthenticationPolicyRegionEntity>> regionsByPolicy =
        authenticationPolicyRegionRepository.findAllByPolicyIdIn(policyIds).stream()
            .collect(Collectors.groupingBy(AuthenticationPolicyRegionEntity::getPolicyId));
    Set<String> groupIds = null;
    for (AuthenticationPolicyEntity policy : policies) {
      List<AuthenticationPolicySubjectEntity> subjects =
          subjectsByPolicy.getOrDefault(policy.getId(), List.of());
      if (isExcluded(userId, subjects)) {
        continue;
      }
      if (policy.getUserScope() == AuthenticationPolicyUserScope.CUSTOM) {
        if (groupIds == null) {
          groupIds =
              userGroupMemberRepository.findByUserId(userId).stream()
                  .map(UserGroupMemberEntity::getGroupId)
                  .collect(Collectors.toSet());
        }
        if (!matchesSubjects(userId, groupIds, policy, subjects)) {
          continue;
        }
      }
      if (!matchesTime(policy, now)) {
        continue;
      }
      if (!matchesRegion(policy, regionsByPolicy.getOrDefault(policy.getId(), List.of()), geoLocation)) {
        continue;
      }
      if (policy.getEffect() == AuthenticationPolicyEffect.DENY) {
        return AuthenticationPolicyDecision.deny(policy.getId());
      }
      return Boolean.TRUE.equals(policy.getRequireMfa())
          ? AuthenticationPolicyDecision.allowWithMfa(policy.getId())
          : AuthenticationPolicyDecision.allow();
    }
    return AuthenticationPolicyDecision.allow();
  }

  private boolean isExcluded(String userId, List<AuthenticationPolicySubjectEntity> subjects) {
    return subjects.stream()
        .anyMatch(
            subject ->
                Boolean.TRUE.equals(subject.getExcluded())
                    && subject.getSubjectType() == AuthenticationPolicySubjectType.USER
                    && userId.equals(subject.getSubjectId()));
  }

  private boolean matchesSubjects(
      String userId,
      Set<String> groupIds,
      AuthenticationPolicyEntity policy,
      List<AuthenticationPolicySubjectEntity> subjects) {
    Set<String> matchedOrganizations = new HashSet<>();
    for (AuthenticationPolicySubjectEntity subject : subjects) {
      if (Boolean.TRUE.equals(subject.getExcluded())) {
        continue;
      }
      switch (subject.getSubjectType()) {
        case USER -> {
          if (userId.equals(subject.getSubjectId())) {
            return true;
          }
        }
        case USER_GROUP -> {
          if (groupIds.contains(subject.getSubjectId())) {
            return true;
          }
        }
        case ORGANIZATION -> {
          if (matchedOrganizations.contains(subject.getSubjectId())) {
            continue;
          }
          matchedOrganizations.add(subject.getSubjectId());
          if (organizationRepository.getOrgMemberList(subject.getSubjectId()).contains(userId)) {
            return true;
          }
        }
      }
    }
    return false;
  }

  private boolean matchesTime(AuthenticationPolicyEntity policy, Instant now) {
    if (policy.getTimeScope() == AuthenticationPolicyTimeScope.UNLIMITED) {
      return true;
    }
    return policy.getStartTime() != null
        && policy.getEndTime() != null
        && !now.isBefore(policy.getStartTime())
        && now.isBefore(policy.getEndTime());
  }

  private boolean matchesRegion(
      AuthenticationPolicyEntity policy,
      List<AuthenticationPolicyRegionEntity> regions,
      GeoLocation geoLocation) {
    AuthenticationPolicyRegionScope scope = policy.getRegionScope();
    if (scope == AuthenticationPolicyRegionScope.UNLIMITED) {
      return true;
    }
    if (geoLocation == null || !StringUtils.hasText(geoLocation.getProvinceCode())) {
      return false;
    }
    boolean inside =
        regions.stream().anyMatch(region -> geoLocation.getProvinceCode().equals(region.getRegionCode()));
    return scope == AuthenticationPolicyRegionScope.INSIDE ? inside : !inside;
  }

  private final AuthenticationPolicyRepository authenticationPolicyRepository;
  private final AuthenticationPolicySubjectRepository authenticationPolicySubjectRepository;
  private final AuthenticationPolicyRegionRepository authenticationPolicyRegionRepository;
  private final UserGroupMemberRepository userGroupMemberRepository;
  private final OrganizationRepository organizationRepository;

  public AuthenticationPolicyEvaluator(
      AuthenticationPolicyRepository authenticationPolicyRepository,
      AuthenticationPolicySubjectRepository authenticationPolicySubjectRepository,
      AuthenticationPolicyRegionRepository authenticationPolicyRegionRepository,
      UserGroupMemberRepository userGroupMemberRepository,
      OrganizationRepository organizationRepository) {
    this.authenticationPolicyRepository = authenticationPolicyRepository;
    this.authenticationPolicySubjectRepository = authenticationPolicySubjectRepository;
    this.authenticationPolicyRegionRepository = authenticationPolicyRegionRepository;
    this.userGroupMemberRepository = userGroupMemberRepository;
    this.organizationRepository = organizationRepository;
  }
}
