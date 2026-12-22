package cn.tolim.brainid.mgt.service.authn.impl;

import cn.tolim.brainid.audit.context.AuditContext;
import cn.tolim.brainid.audit.entity.Target;
import cn.tolim.brainid.audit.enums.TargetType;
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
import cn.tolim.brainid.mgt.pojo.query.authn.AuthenticationPolicyListQuery;
import cn.tolim.brainid.mgt.pojo.result.authn.AuthenticationPolicyResult;
import cn.tolim.brainid.mgt.pojo.result.authn.AuthenticationPolicySubjectResult;
import cn.tolim.brainid.mgt.pojo.result.authn.RegionOptionResult;
import cn.tolim.brainid.mgt.pojo.save.authn.AuthenticationPolicySaveParam;
import cn.tolim.brainid.mgt.pojo.save.authn.AuthenticationPolicySubjectParam;
import cn.tolim.brainid.mgt.service.authn.AuthenticationPolicyRegionCatalog;
import cn.tolim.brainid.mgt.service.authn.AuthenticationPolicyService;
import cn.tolim.brainid.support.exception.BrainIdException;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.repository.page.domain.Page;
import cn.tolim.brainid.support.repository.page.domain.PageModel;
import jakarta.persistence.criteria.Predicate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.apache.commons.lang3.StringUtils;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthenticationPolicyServiceImpl implements AuthenticationPolicyService {

  @Override
  public Page<AuthenticationPolicyResult> getPolicyList(
      PageModel pageModel, AuthenticationPolicyListQuery query) {
    Specification<AuthenticationPolicyEntity> specification =
        (root, criteriaQuery, builder) -> {
          List<Predicate> predicates = new ArrayList<>();
          if (StringUtils.isNotBlank(query.getName())) {
            predicates.add(
                builder.like(
                    builder.lower(root.get("name")),
                    "%" + query.getName().trim().toLowerCase() + "%"));
          }
          if (query.getEnabled() != null) {
            predicates.add(builder.equal(root.get("enabled"), query.getEnabled()));
          }
          return builder.and(predicates.toArray(Predicate[]::new));
        };
    PageRequest pageRequest =
        PageRequest.of(
            pageModel.getCurrent(),
            pageModel.getPageSize(),
            Sort.by(Sort.Order.asc("priority"), Sort.Order.asc("createTime")));
    org.springframework.data.domain.Page<AuthenticationPolicyEntity> page =
        authenticationPolicyRepository.findAll(specification, pageRequest);
    List<String> ids = page.getContent().stream().map(AuthenticationPolicyEntity::getId).toList();
    Map<String, List<AuthenticationPolicySubjectEntity>> subjectsByPolicy =
        ids.isEmpty()
            ? Collections.emptyMap()
            : authenticationPolicySubjectRepository.findAllByPolicyIdIn(ids).stream()
                .collect(Collectors.groupingBy(AuthenticationPolicySubjectEntity::getPolicyId));
    Map<String, List<AuthenticationPolicyRegionEntity>> regionsByPolicy =
        ids.isEmpty()
            ? Collections.emptyMap()
            : authenticationPolicyRegionRepository.findAllByPolicyIdIn(ids).stream()
                .collect(Collectors.groupingBy(AuthenticationPolicyRegionEntity::getPolicyId));
    List<AuthenticationPolicyResult> results =
        page.getContent().stream()
            .map(
                entity ->
                    toResult(
                        entity,
                        subjectsByPolicy.getOrDefault(entity.getId(), List.of()),
                        regionsByPolicy.getOrDefault(entity.getId(), List.of())))
            .toList();
    Page<AuthenticationPolicyResult> result = new Page<>();
    result.setList(results);
    result.setPagination(
        Page.Pagination.builder()
            .total(page.getTotalElements())
            .totalPages(page.getTotalPages())
            .current(page.getNumber() + 1)
            .build());
    return result;
  }

  @Override
  public AuthenticationPolicyResult getPolicy(String id) {
    AuthenticationPolicyEntity entity = findPolicy(id);
    return toResult(
        entity,
        authenticationPolicySubjectRepository.findAllByPolicyId(id),
        authenticationPolicyRegionRepository.findAllByPolicyId(id));
  }

  @Override
  @Transactional(rollbackFor = Exception.class)
  public String createPolicy(AuthenticationPolicySaveParam param) {
    validate(param);
    AuthenticationPolicyEntity entity = buildEntity(param);
    entity.setEnabled(Boolean.TRUE);
    authenticationPolicyRepository.save(entity);
    replaceConditions(entity.getId(), param);
    setAuditTarget(entity);
    return entity.getId();
  }

  @Override
  @Transactional(rollbackFor = Exception.class)
  public Boolean updatePolicy(String id, AuthenticationPolicySaveParam param) {
    validate(param);
    AuthenticationPolicyEntity entity = findPolicy(id);
    apply(entity, param);
    authenticationPolicyRepository.save(entity);
    replaceConditions(id, param);
    setAuditTarget(entity);
    return Boolean.TRUE;
  }

  @Override
  @Transactional(rollbackFor = Exception.class)
  public Boolean deletePolicy(String id) {
    AuthenticationPolicyEntity entity = findPolicy(id);
    authenticationPolicySubjectRepository.deleteAll(
        authenticationPolicySubjectRepository.findAllByPolicyId(id));
    authenticationPolicyRegionRepository.deleteAll(
        authenticationPolicyRegionRepository.findAllByPolicyId(id));
    authenticationPolicyRepository.deleteById(id);
    setAuditTarget(entity);
    return Boolean.TRUE;
  }

  @Override
  @Transactional(rollbackFor = Exception.class)
  public Boolean updatePolicyStatus(String id, boolean enabled) {
    AuthenticationPolicyEntity entity = findPolicy(id);
    entity.setEnabled(enabled);
    authenticationPolicyRepository.save(entity);
    setAuditTarget(entity);
    return Boolean.TRUE;
  }

  @Override
  public List<RegionOptionResult> getRegions() {
    return regionCatalog.list();
  }

  private AuthenticationPolicyEntity findPolicy(String id) {
    return authenticationPolicyRepository
        .findById(id)
        .orElseThrow(
            () ->
                new BrainIdException(
                    Messages.get("error.mgt.authentication_policy.not_found"), HttpStatus.NOT_FOUND));
  }

  private void apply(AuthenticationPolicyEntity entity, AuthenticationPolicySaveParam param) {
    entity.setName(param.getName().trim());
    entity.setRemark(StringUtils.trimToNull(param.getDescription()));
    entity.setPriority(param.getPriority());
    entity.setEffect(param.getEffect());
    entity.setUserScope(param.getUserScope());
    entity.setTimeScope(param.getTimeScope());
    entity.setStartTime(param.getTimeScope() == AuthenticationPolicyTimeScope.CUSTOM ? param.getStartTime() : null);
    entity.setEndTime(param.getTimeScope() == AuthenticationPolicyTimeScope.CUSTOM ? param.getEndTime() : null);
    entity.setRegionScope(param.getRegionScope());
    entity.setRequireMfa(Boolean.TRUE.equals(param.getRequireMfa()));
  }

  private AuthenticationPolicyEntity buildEntity(AuthenticationPolicySaveParam param) {
    AuthenticationPolicyEntity entity = new AuthenticationPolicyEntity();
    apply(entity, param);
    return entity;
  }

  private void validate(AuthenticationPolicySaveParam param) {
    if (param.getUserScope() == AuthenticationPolicyUserScope.CUSTOM
        && (param.getSubjects() == null || param.getSubjects().isEmpty())) {
      throw badRequest("error.mgt.authentication_policy.subjects_required");
    }
    if (param.getTimeScope() == AuthenticationPolicyTimeScope.CUSTOM) {
      if (param.getStartTime() == null || param.getEndTime() == null) {
        throw badRequest("error.mgt.authentication_policy.time_range_required");
      }
      if (!param.getStartTime().isBefore(param.getEndTime())) {
        throw badRequest("error.mgt.authentication_policy.time_range_invalid");
      }
    }
    if (param.getRegionScope() != AuthenticationPolicyRegionScope.UNLIMITED) {
      if (param.getRegionCodes() == null || param.getRegionCodes().isEmpty()) {
        throw badRequest("error.mgt.authentication_policy.region_required");
      }
      Set<String> codes = new HashSet<>(param.getRegionCodes());
      if (codes.size() != param.getRegionCodes().size()
          || codes.stream().anyMatch(code -> !regionCatalog.contains(code))) {
        throw badRequest("error.mgt.authentication_policy.region_invalid");
      }
    }
    if (param.getEffect() == AuthenticationPolicyEffect.DENY
        && Boolean.TRUE.equals(param.getRequireMfa())) {
      throw badRequest("error.mgt.authentication_policy.deny_requires_mfa");
    }
  }

  private BrainIdException badRequest(String key) {
    return new BrainIdException(Messages.get(key), HttpStatus.BAD_REQUEST);
  }

  private void replaceConditions(String policyId, AuthenticationPolicySaveParam param) {
    List<AuthenticationPolicySubjectEntity> oldSubjects =
        authenticationPolicySubjectRepository.findAllByPolicyId(policyId);
    List<AuthenticationPolicyRegionEntity> oldRegions =
        authenticationPolicyRegionRepository.findAllByPolicyId(policyId);
    authenticationPolicySubjectRepository.deleteAll(oldSubjects);
    authenticationPolicyRegionRepository.deleteAll(oldRegions);

    List<AuthenticationPolicySubjectEntity> newSubjects = new ArrayList<>();
    if (param.getUserScope() == AuthenticationPolicyUserScope.CUSTOM
        && param.getSubjects() != null) {
      for (AuthenticationPolicySubjectParam subject : param.getSubjects()) {
        newSubjects.add(
            new AuthenticationPolicySubjectEntity()
                .setPolicyId(policyId)
                .setSubjectType(subject.getSubjectType())
                .setSubjectId(subject.getSubjectId())
                .setExcluded(Boolean.FALSE));
      }
    }
    if (param.getExcludedUserIds() != null) {
      for (String userId : param.getExcludedUserIds()) {
        newSubjects.add(
            new AuthenticationPolicySubjectEntity()
                .setPolicyId(policyId)
                .setSubjectType(AuthenticationPolicySubjectType.USER)
                .setSubjectId(userId)
                .setExcluded(Boolean.TRUE));
      }
    }
    authenticationPolicySubjectRepository.saveAll(newSubjects);

    if (param.getRegionScope() != AuthenticationPolicyRegionScope.UNLIMITED
        && param.getRegionCodes() != null) {
      Set<String> uniqueCodes = new HashSet<>(param.getRegionCodes());
      authenticationPolicyRegionRepository.saveAll(
          uniqueCodes.stream()
              .map(
                  code ->
                      new AuthenticationPolicyRegionEntity()
                          .setPolicyId(policyId)
                          .setRegionCode(code))
              .toList());
    }
  }

  private AuthenticationPolicyResult toResult(
      AuthenticationPolicyEntity entity,
      List<AuthenticationPolicySubjectEntity> subjects,
      List<AuthenticationPolicyRegionEntity> regions) {
    AuthenticationPolicyResult result = new AuthenticationPolicyResult();
    result.setId(entity.getId());
    result.setName(entity.getName());
    result.setDescription(entity.getRemark());
    result.setPriority(entity.getPriority());
    result.setEffect(entity.getEffect());
    result.setUserScope(entity.getUserScope());
    result.setSubjects(
        subjects.stream()
            .filter(subject -> !Boolean.TRUE.equals(subject.getExcluded()))
            .map(
                subject -> {
                  AuthenticationPolicySubjectResult item = new AuthenticationPolicySubjectResult();
                  item.setSubjectType(subject.getSubjectType());
                  item.setSubjectId(subject.getSubjectId());
                  return item;
                })
            .toList());
    result.setExcludedUserIds(
        subjects.stream()
            .filter(subject -> Boolean.TRUE.equals(subject.getExcluded()))
            .map(AuthenticationPolicySubjectEntity::getSubjectId)
            .toList());
    result.setTimeScope(entity.getTimeScope());
    result.setStartTime(entity.getStartTime());
    result.setEndTime(entity.getEndTime());
    result.setRegionScope(entity.getRegionScope());
    result.setRegionCodes(regions.stream().map(AuthenticationPolicyRegionEntity::getRegionCode).toList());
    result.setRequireMfa(entity.getRequireMfa());
    result.setEnabled(entity.getEnabled());
    result.setCreateTime(entity.getCreateTime());
    result.setUpdateTime(entity.getUpdateTime());
    return result;
  }

  private void setAuditTarget(AuthenticationPolicyEntity entity) {
    AuditContext.setTarget(
        Target.builder()
            .id(entity.getId())
            .name(entity.getName())
            .type(TargetType.AUTHENTICATION_POLICY)
            .build());
  }

  private final AuthenticationPolicyRepository authenticationPolicyRepository;
  private final AuthenticationPolicySubjectRepository authenticationPolicySubjectRepository;
  private final AuthenticationPolicyRegionRepository authenticationPolicyRegionRepository;
  private final AuthenticationPolicyRegionCatalog regionCatalog;

  public AuthenticationPolicyServiceImpl(
      AuthenticationPolicyRepository authenticationPolicyRepository,
      AuthenticationPolicySubjectRepository authenticationPolicySubjectRepository,
      AuthenticationPolicyRegionRepository authenticationPolicyRegionRepository,
      AuthenticationPolicyRegionCatalog regionCatalog) {
    this.authenticationPolicyRepository = authenticationPolicyRepository;
    this.authenticationPolicySubjectRepository = authenticationPolicySubjectRepository;
    this.authenticationPolicyRegionRepository = authenticationPolicyRegionRepository;
    this.regionCatalog = regionCatalog;
  }
}
