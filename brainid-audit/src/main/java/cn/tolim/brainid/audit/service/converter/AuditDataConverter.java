package cn.tolim.brainid.audit.service.converter;

import cn.tolim.brainid.audit.endpoint.pojo.AuditListQuery;
import cn.tolim.brainid.audit.endpoint.pojo.AuditListResult;
import cn.tolim.brainid.audit.entity.AuditEntity;
import cn.tolim.brainid.communal.entity.account.UserEntity;
import cn.tolim.brainid.communal.entity.setting.AdministratorEntity;
import cn.tolim.brainid.communal.repository.account.UserRepository;
import cn.tolim.brainid.communal.repository.setting.AdministratorRepository;
import cn.tolim.brainid.support.context.ApplicationContextHelp;
import cn.tolim.brainid.support.repository.page.domain.Page;
import cn.tolim.brainid.support.repository.page.domain.PageModel;
import cn.tolim.brainid.support.security.userdetails.UserDetails;
import cn.tolim.brainid.support.security.userdetails.UserType;
import cn.tolim.brainid.support.security.util.SecurityUtils;
import jakarta.persistence.criteria.Order;
import jakarta.persistence.criteria.Predicate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;

@Component
public class AuditDataConverter {
  public static final String SORT_EVENT_TIME = "eventTime";

  public Page<AuditListResult> entityConvertToAuditListResult(
      org.springframework.data.domain.Page<AuditEntity> auditEntityPage, PageModel page) {
    List<AuditListResult> list = new ArrayList<>();

    auditEntityPage.forEach(audit -> {
      AuditListResult result = new AuditListResult();
      result.setId(audit.getId());
      result.setEventStatus(audit.getEventStatus());
      result.setEventType(audit.getEventType().getDesc());
      result.setEventTime(audit.getEventTime());

      result.setUserAgent(audit.getUserAgent());
      result.setGeoLocation(audit.getGeoLocation());

      result.setUserId(audit.getActorId());
      result.setUsername(getUsername(audit.getActorType(), audit.getActorId()));

      result.setUserType(audit.getActorType().getType());

      result.setTargets(audit.getTargets());
      list.add(result);
    });

    Page<AuditListResult> result = new Page<>();
    result.setPagination(
        Page.Pagination.builder()
            .total(auditEntityPage.getTotalElements())
            .totalPages(auditEntityPage.getTotalPages())
            .current(page.getCurrent() + 1)
            .build());
    result.setList(list);

    return result;
  }

  private String getUsername(UserType actorType, String actorId) {
    if (!StringUtils.hasText(actorId)) {
      return null;
    }
    if (UserType.USER.equals(actorType)) {
      UserRepository repository = ApplicationContextHelp.getBean(UserRepository.class);
      UserEntity user = repository.findById(actorId).orElse(new UserEntity());
      return Objects.toString(user.getFullName(), user.getUsername());
    }
    if (UserType.ADMIN.equals(actorType)) {
      AdministratorRepository repository =
          ApplicationContextHelp.getBean(AdministratorRepository.class);
      AdministratorEntity administrator =
          repository.findById(actorId).orElse(new AdministratorEntity());
      return administrator.getUsername();
    }
    return "";
  }

  public Specification<AuditEntity> auditListRequestConvertToSpecification(
      AuditListQuery query, PageModel page) {
    return (root, criteriaQuery, criteriaBuilder) -> {
      ArrayList<Predicate> predicates = new ArrayList<>();
      ArrayList<Order> orders = new ArrayList<>();
      UserDetails currentUser = SecurityUtils.getCurrentUser();
      UserType loginUserType = currentUser.getUserType();

      String actorId = null;
      if (UserType.ADMIN.equals(loginUserType)) {
        if (StringUtils.hasText(query.getUsername())) {
          UserRepository userRepository = ApplicationContextHelp.getBean(UserRepository.class);
          List<UserEntity> userList =
              userRepository.findByFullNameLike("%" + query.getUsername() + "%");

          if (!CollectionUtils.isEmpty(userList)) {
            List<String> userIds = userList.stream().map(UserEntity::getId).toList();
            predicates.add(criteriaBuilder.in(root.get("actorId")).value(userIds));
          } else {
            return null;
          }
        } else if (UserType.ADMIN.getType().equals(query.getUserType())) {
          actorId = currentUser.getId();
        }

        predicates.add(criteriaBuilder.equal(root.get("actorType"), query.getUserType()));
      }

      if (UserType.USER.equals(loginUserType)) {
        actorId = currentUser.getId();
      }
      if (StringUtils.hasText(actorId)) {
        predicates.add(criteriaBuilder.equal(root.get("actorId"), currentUser.getId()));
      }

      if (!CollectionUtils.isEmpty(query.getEventType())) {
        predicates.add(criteriaBuilder.in(root.get("eventType")).value(query.getEventType()));
      }

      if (Objects.nonNull(query.getEventStatus())) {
        predicates.add(criteriaBuilder.equal(root.get("eventStatus"), query.getEventStatus()));
      }

      if (Objects.nonNull(query.getStartEventTime()) && Objects.nonNull(query.getEndEventTime())) {
        predicates.add(
            criteriaBuilder.between(
                root.get("eventTime"), query.getStartEventTime(), query.getEndEventTime()));
      }

      criteriaQuery.orderBy(criteriaBuilder.desc(root.get("eventTime")));
      for (PageModel.Sort sort : page.getSorts()) {
        if (org.apache.commons.lang3.StringUtils.equals(sort.getSorter(), SORT_EVENT_TIME)) {
          if (sort.getAsc()) {
            orders.add(criteriaBuilder.asc(root.get("eventTime")));
          }
        }
      }
      criteriaQuery.orderBy(orders);
      criteriaQuery.where(criteriaBuilder.and(predicates.toArray(new Predicate[0])));
      return criteriaQuery.getRestriction();
    };
  }
}
