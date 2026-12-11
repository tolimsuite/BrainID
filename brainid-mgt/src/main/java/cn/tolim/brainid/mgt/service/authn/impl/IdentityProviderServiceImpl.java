package cn.tolim.brainid.mgt.service.authn.impl;

import static cn.tolim.brainid.communal.constant.ConfigBeanNameConstants.DEFAULT_SECURITY_FILTER_CHAIN;

import cn.tolim.brainid.audit.context.AuditContext;
import cn.tolim.brainid.audit.entity.Target;
import cn.tolim.brainid.audit.enums.TargetType;
import cn.tolim.brainid.authentication.core.exception.IdentityProviderNotExistException;
import cn.tolim.brainid.communal.entity.authn.IdentityProviderEntity;
import cn.tolim.brainid.communal.repository.authentication.IdentityProviderRepository;
import cn.tolim.brainid.mgt.converter.authn.IdentityProviderConverter;
import cn.tolim.brainid.mgt.pojo.query.authn.IdentityProviderListQuery;
import cn.tolim.brainid.mgt.pojo.result.authn.IdentityProviderCreateResult;
import cn.tolim.brainid.mgt.pojo.result.authn.IdentityProviderListResult;
import cn.tolim.brainid.mgt.pojo.result.authn.IdentityProviderResult;
import cn.tolim.brainid.mgt.pojo.save.authn.IdentityProviderCreateParam;
import cn.tolim.brainid.mgt.pojo.update.authn.IdpUpdateParam;
import cn.tolim.brainid.mgt.service.authn.IdentityProviderService;
import cn.tolim.brainid.support.context.ApplicationContextHelp;
import cn.tolim.brainid.support.exception.BrainIdException;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.repository.page.domain.Page;
import cn.tolim.brainid.support.repository.page.domain.PageModel;
import cn.tolim.brainid.support.util.BeanUtils;
import java.util.List;
import java.util.Optional;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@AllArgsConstructor
public class IdentityProviderServiceImpl implements IdentityProviderService {

  @Override
  public Boolean identityProviderIsEnable(String id) {
    Optional<IdentityProviderEntity> optional = identityProviderRepository.findById(id);
    return optional.isPresent() && optional.get().getEnabled();
  }

  @Override
  public List<IdentityProviderEntity> getByIdentityProvider(String provider) {
    return identityProviderRepository.findByType(provider);
  }

  @Override
  public Page<IdentityProviderListResult> getIdentityProviderList(
      PageModel pageModel, IdentityProviderListQuery query) {
    Specification<IdentityProviderEntity> specification =
        identityProviderConverter.queryIdentityProviderListParamConvertToSpecification(query);
    PageRequest request = PageRequest.of(pageModel.getCurrent(), pageModel.getPageSize());
    org.springframework.data.domain.Page<IdentityProviderEntity> list =
        identityProviderRepository.findAll(specification, request);
    return identityProviderConverter.entityConverterToIdentityProviderResult(list);
  }

  @Override
  public IdentityProviderResult getIdentityProvider(String id) {
    Optional<IdentityProviderEntity> optional = identityProviderRepository.findById(id);
    if (optional.isPresent()) {
      return identityProviderConverter.entityConverterToIdentityProviderDetailResult(
          optional.get());
    }
    return new IdentityProviderResult();
  }

  @Override
  @Transactional(rollbackFor = Exception.class)
  public IdentityProviderCreateResult createIdp(IdentityProviderCreateParam param) {

    IdentityProviderEntity data =
        identityProviderConverter.identityProviderCreateParamConverterToEntity(param);
    identityProviderRepository.save(data);
    ApplicationContextHelp.refresh(DEFAULT_SECURITY_FILTER_CHAIN);
    AuditContext.setTarget(
        Target.builder()
            .id(data.getId())
            .name(data.getName())
            .type(TargetType.IDENTITY_PROVIDER)
            .build());
    return IdentityProviderCreateResult.builder()
        .id(String.valueOf(data.getId()))
        .type(data.getType())
        .build();
  }

  @Override
  public Boolean updateIdentityProvider(IdpUpdateParam param) {
    Optional<IdentityProviderEntity> optional = identityProviderRepository.findById(param.getId());
    if (optional.isPresent()) {
      IdentityProviderEntity entity = optional.get();

      IdentityProviderEntity data =
          identityProviderConverter.identityProviderUpdateParamConverterToEntity(param);
      BeanUtils.merge(data, entity);
      identityProviderRepository.save(entity);
      ApplicationContextHelp.refresh(DEFAULT_SECURITY_FILTER_CHAIN);
      AuditContext.setTarget(
          Target.builder()
              .id(entity.getId())
              .name(entity.getName())
              .type(TargetType.IDENTITY_PROVIDER)
              .typeName(TargetType.IDENTITY_PROVIDER.getDesc())
              .build());
      return true;
    }
    throw new IdentityProviderNotExistException();
  }

  @Override
  public Boolean deleteIdentityProvider(String id) {
    Optional<IdentityProviderEntity> optional = identityProviderRepository.findById(id);

    if (optional.isEmpty()) {
      AuditContext.setContent(
          Messages.get("error.mgt.identity_provider.delete_failed_not_found"));
      log.warn(AuditContext.getContent());
      throw new BrainIdException(AuditContext.getContent());
    }
    identityProviderRepository.deleteById(id);
    ApplicationContextHelp.refresh(DEFAULT_SECURITY_FILTER_CHAIN);
    AuditContext.setTarget(
        Target.builder()
            .id(id)
            .name(optional.get().getName())
            .type(TargetType.IDENTITY_PROVIDER)
            .build());
    return Boolean.TRUE;
  }

  @Override
  public Boolean updateIdentityProviderStatus(String id, Boolean enabled) {
    Optional<IdentityProviderEntity> optional = identityProviderRepository.findById(id);

    if (optional.isEmpty()) {
      AuditContext.setContent(
          Messages.get("error.mgt.identity_provider.delete_failed_not_found"));
      log.warn(AuditContext.getContent());
      throw new BrainIdException(AuditContext.getContent());
    }
    boolean result = identityProviderRepository.updateIdentityProviderStatus(id, enabled) > 0;
    ApplicationContextHelp.refresh(DEFAULT_SECURITY_FILTER_CHAIN);
    AuditContext.setTarget(
        Target.builder()
            .id(id)
            .name(optional.get().getName())
            .type(TargetType.IDENTITY_PROVIDER)
            .build());
    return result;
  }

  private final IdentityProviderConverter identityProviderConverter;

  private final IdentityProviderRepository identityProviderRepository;
}
