package cn.tolim.brainid.portal.service.impl;

import cn.tolim.brainid.communal.entity.account.UserGroupMemberEntity;
import cn.tolim.brainid.communal.entity.account.po.OrganizationMemberPO;
import cn.tolim.brainid.communal.entity.app.AppEntity;
import cn.tolim.brainid.communal.entity.app.po.AppGroupPO;
import cn.tolim.brainid.communal.entity.app.query.AppGroupQueryParam;
import cn.tolim.brainid.communal.repository.account.OrganizationMemberRepository;
import cn.tolim.brainid.communal.repository.account.UserGroupMemberRepository;
import cn.tolim.brainid.communal.repository.app.AppGroupRepository;
import cn.tolim.brainid.communal.repository.app.AppRepository;
import cn.tolim.brainid.portal.converter.AppConverter;
import cn.tolim.brainid.portal.converter.AppGroupConverter;
import cn.tolim.brainid.portal.pojo.query.GetAppGroupListQuery;
import cn.tolim.brainid.portal.pojo.query.GetAppListQuery;
import cn.tolim.brainid.portal.pojo.result.AppGroupListResult;
import cn.tolim.brainid.portal.pojo.result.GetAppListResult;
import cn.tolim.brainid.portal.service.AppService;
import cn.tolim.brainid.support.repository.page.domain.Page;
import cn.tolim.brainid.support.repository.page.domain.PageModel;
import cn.tolim.brainid.support.security.userdetails.Application;
import cn.tolim.brainid.support.security.userdetails.UserDetails;
import cn.tolim.brainid.support.security.util.SecurityUtils;
import com.google.common.collect.Lists;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;
import org.jspecify.annotations.NonNull;
import org.springframework.stereotype.Service;

@Service
public class AppServiceImpl implements AppService {

  @Override
  public Page<GetAppListResult> getAppList(GetAppListQuery appQuery, PageModel pageModel) {
    UserDetails userDetails = SecurityUtils.getCurrentUser();
    Stream<Application> stream = userDetails.getApplications().stream();

    if (org.apache.commons.lang3.StringUtils.isNoneBlank(appQuery.getName())) {
      stream =
          stream.filter(t -> t.getName().toUpperCase().contains(appQuery.getName().toUpperCase()));
    }

    if (Objects.nonNull(appQuery.getGroupId())) {
      stream =
          stream
              .filter(t -> Objects.nonNull(t.getGroups()))
              .filter(t ->
                  t.getGroups().stream()
                      .anyMatch(applicationGroup ->
                          applicationGroup.getId().equals(appQuery.getGroupId())));
    }
    List<Application> applications = stream.toList();
    List<AppEntity> appList =
        appRepository.findByIdIn(applications.stream().map(Application::getId).toList());
    if (Objects.nonNull(appQuery.getProtocol())) {
      appList =
          appList.stream()
              .filter(app -> appQuery.getProtocol().equals(app.getProtocol()))
              .toList();
    }

    return appConverter.toAppListPage(appList, pageModel);
  }

  @Override
  public List<AppGroupListResult> getAppGroupList(GetAppGroupListQuery query) {

    AppGroupQueryParam param = appGroupConverter.toQueryParam(query);

    String userId = SecurityUtils.getCurrentUserId();
    List<AppGroupPO> list = appGroupRepository.getAppGroupList(getSubjectIds(userId), param);
    return appGroupConverter.toAppGroupList(list);
  }

  @Override
  public Long getAppCount(String groupId) {
    UserDetails userDetails = SecurityUtils.getCurrentUser();
    Stream<Application> stream = userDetails.getApplications().stream();
    return stream
        .filter(t -> Objects.nonNull(t.getGroups()))
        .filter(t ->
            t.getGroups().stream()
                .anyMatch(applicationGroup -> applicationGroup.getId().equals(groupId)))
        .count();
  }

  @Override
  public Long getAppCount() {
    UserDetails userDetails = SecurityUtils.getCurrentUser();
    Stream<Application> stream = userDetails.getApplications().stream();
    return stream.count();
  }

  @NonNull
  private List<String> getSubjectIds(String userId) {
    List<String> paramList = Lists.newArrayList();

    List<String> groupIdList =
        userGroupMemberRepository.findByUserId(userId).stream()
            .map(UserGroupMemberEntity::getGroupId)
            .toList();

    List<String> orgId =
        organizationMemberRepository.findAllPoByUserId(userId).stream()
            .map(OrganizationMemberPO::getOrgId)
            .toList();
    paramList.addAll(groupIdList);
    paramList.addAll(orgId);
    paramList.add(userId);
    return paramList;
  }

  private final AppRepository appRepository;

  private final AppConverter appConverter;

  private final AppGroupRepository appGroupRepository;

  private final AppGroupConverter appGroupConverter;

  private final UserGroupMemberRepository userGroupMemberRepository;

  private final OrganizationMemberRepository organizationMemberRepository;

  public AppServiceImpl(
      AppRepository appRepository,
      AppConverter appConverter,
      AppGroupRepository appGroupRepository,
      AppGroupConverter appGroupConverter,
      UserGroupMemberRepository userGroupMemberRepository,
      OrganizationMemberRepository organizationMemberRepository) {
    this.appRepository = appRepository;
    this.appConverter = appConverter;
    this.appGroupRepository = appGroupRepository;
    this.appGroupConverter = appGroupConverter;
    this.userGroupMemberRepository = userGroupMemberRepository;
    this.organizationMemberRepository = organizationMemberRepository;
  }
}
