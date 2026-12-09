package cn.tolim.brainid.audit.service.impl;

import static cn.tolim.brainid.support.security.userdetails.UserType.USER;

import cn.tolim.brainid.audit.endpoint.pojo.AuditListQuery;
import cn.tolim.brainid.audit.endpoint.pojo.AuditListResult;
import cn.tolim.brainid.audit.endpoint.pojo.DictResult;
import cn.tolim.brainid.audit.entity.AuditEntity;
import cn.tolim.brainid.audit.event.type.EventType;
import cn.tolim.brainid.audit.repository.AuditRepository;
import cn.tolim.brainid.audit.service.AuditService;
import cn.tolim.brainid.audit.service.converter.AuditDataConverter;
import cn.tolim.brainid.support.exception.BadParamsException;
import cn.tolim.brainid.support.repository.page.domain.Page;
import cn.tolim.brainid.support.repository.page.domain.PageModel;
import cn.tolim.brainid.support.security.userdetails.UserType;
import cn.tolim.brainid.support.security.util.SecurityUtils;
import java.util.*;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;

@Service
@RequiredArgsConstructor
public class AuditServiceImpl implements AuditService {

  @Override
  public Page<AuditListResult> getAuditList(AuditListQuery query, PageModel page) {
    if (USER.equals(SecurityUtils.getCurrentUser().getUserType())
        && !USER.getType().equals(query.getUserType())) {
      throw new BadParamsException("Invalid user type");
    }

    Specification<AuditEntity> specification =
        auditDataConverter.auditListRequestConvertToSpecification(query, page);
    if (Objects.isNull(specification)) {
      return new Page<>();
    }

    List<Sort.Order> orders = new ArrayList<>();
    for (PageModel.Sort sort : page.getSorts()) {
      orders.add(
          new Sort.Order(
              (sort.getAsc() ? Sort.Direction.ASC : Sort.Direction.DESC), sort.getSorter()));
    }

    PageRequest request = PageRequest.of(page.getCurrent(), page.getPageSize(), Sort.by(orders));

    return auditDataConverter.entityConvertToAuditListResult(
        auditRepository.findAll(specification, request), page);
  }

  @Override
  public List<DictResult> getAuditDict(String userType) {
    List<EventType> types = Arrays.asList(EventType.values());

    List<DictResult> list =
        types.stream().map(EventType::getResource).toList().stream().distinct().toList().stream()
            .map(resource -> {
              DictResult group = new DictResult();
              group.setName(resource.getName());
              group.setCode(resource.getCode());
              return group;
            })
            .collect(Collectors.toList());

    list.forEach(dict -> {
      Set<DictResult.AuditType> auditTypes = new LinkedHashSet<>();
      types.stream()
          .filter(auditType -> auditType.getResource().getCode().equals(dict.getCode()))
          .forEach(auditType -> {
            if (auditType.getUserTypes().stream()
                .map(UserType::getType)
                .toList()
                .contains(userType)) {
              DictResult.AuditType type = new DictResult.AuditType();
              type.setName(auditType.getDesc());
              type.setCode(auditType.getCode());
              auditTypes.add(type);
            }
          });
      dict.setTypes(auditTypes);
    });
    list =
        list.stream()
            .filter(i -> !CollectionUtils.isEmpty(i.getTypes()))
            .collect(Collectors.toList());
    return list;
  }

  private final AuditDataConverter auditDataConverter;

  private final AuditRepository auditRepository;
}
