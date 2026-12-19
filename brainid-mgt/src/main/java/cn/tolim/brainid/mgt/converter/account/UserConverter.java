package cn.tolim.brainid.mgt.converter.account;

import static cn.tolim.brainid.support.util.PhoneUtils.getPhoneAreaCode;
import static cn.tolim.brainid.support.util.PhoneUtils.getPhoneNumber;

import cn.tolim.brainid.audit.document.AuditDocument;
import cn.tolim.brainid.audit.document.AuditGeoLocationDocument;
import cn.tolim.brainid.audit.document.AuditUserAgentDocument;
import cn.tolim.brainid.audit.enums.EventStatus;
import cn.tolim.brainid.audit.enums.TargetType;
import cn.tolim.brainid.audit.event.type.EventType;
import cn.tolim.brainid.communal.entity.account.UserDetailEntity;
import cn.tolim.brainid.communal.entity.account.UserEntity;
import cn.tolim.brainid.communal.entity.account.po.UserPO;
import cn.tolim.brainid.communal.entity.app.AppEntity;
import cn.tolim.brainid.communal.repository.app.AppRepository;
import cn.tolim.brainid.mgt.pojo.result.account.BatchUserResult;
import cn.tolim.brainid.mgt.pojo.result.account.UserListResult;
import cn.tolim.brainid.mgt.pojo.result.account.UserLoginAuditListResult;
import cn.tolim.brainid.mgt.pojo.result.account.UserResult;
import cn.tolim.brainid.mgt.pojo.save.account.UserCreateParam;
import cn.tolim.brainid.mgt.pojo.update.account.UserUpdateParam;
import cn.tolim.brainid.support.context.ApplicationContextHelp;
import cn.tolim.brainid.support.repository.page.domain.Page;
import cn.tolim.brainid.support.security.userdetails.DataOrigin;
import cn.tolim.brainid.support.security.userdetails.UserType;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;

@Component
public class UserConverter {

  public Page<UserListResult> userPoConvertToUserListResult(
      org.springframework.data.domain.Page<UserPO> page) {
    Page<UserListResult> result = new Page<>();
    if (!CollectionUtils.isEmpty(page.getContent())) {
      List<UserListResult> list = new ArrayList<>();
      for (UserPO user : page.getContent()) {
        UserListResult userListResult = userPoConvertToUserListResult(user);
        if (StringUtils.isEmpty(userListResult.getAvatar())) {
          userListResult.setAvatar("");
        }
        if (StringUtils.isNotEmpty(user.getPhone())) {
          userListResult.setPhone(
              (StringUtils.isNotEmpty(user.getPhoneAreaCode()) ? "+" + user.getPhoneAreaCode() : "")
                  + user.getPhone());
        }
        list.add(userListResult);
      }
      result.setPagination(
          Page.Pagination.builder()
              .total(page.getTotalElements())
              .totalPages(page.getTotalPages())
              .current(page.getPageable().getPageNumber() + 1)
              .build());
      result.setList(list);
    }
    return result;
  }

  public UserEntity userCreateParamConvertToUserEntity(UserCreateParam param) {
    if (param == null) {
      return null;
    }
    UserEntity userEntity = new UserEntity();
    userEntity.setUserType(UserType.USER);
    userEntity.setRemark(param.getRemark());
    userEntity.setUsername(param.getUsername());
    if (StringUtils.isNotEmpty(param.getEmail())) {
      userEntity.setEmail(param.getEmail());
      userEntity.setEmailVerified(Boolean.TRUE);
    }
    if (StringUtils.isNotEmpty(param.getPhone())) {
      userEntity.setPhone(getPhoneNumber(param.getPhone()));
      userEntity.setPhoneVerified(Boolean.TRUE);
      userEntity.setPhoneAreaCode(getPhoneAreaCode(param.getPhone()));
    }
    userEntity.setFullName(param.getFullName());
    userEntity.setNickName(param.getNickName());
    userEntity.setLastUpdatePasswordTime(LocalDateTime.now());
    userEntity.setStatus(cn.tolim.brainid.communal.enums.UserStatus.ENABLED);
    userEntity.setDataOrigin(DataOrigin.INPUT.getType());
    userEntity.setExpireDate(
        Objects.isNull(param.getExpireDate()) ? LocalDate.of(2116, 12, 31) : param.getExpireDate());
    userEntity.setAuthTotal(0L);
    userEntity.setPassword(
        ApplicationContextHelp.getBean(
                org.springframework.security.crypto.password.PasswordEncoder.class)
            .encode(param.getPassword()));
    return userEntity;
  }

  public UserEntity userUpdateParamConvertToUserEntity(UserUpdateParam param) {
    if (param == null) {
      return null;
    }
    UserEntity userEntity = new UserEntity();
    userEntity.setId(param.getId());
    userEntity.setRemark(param.getRemark());
    if (StringUtils.isNotEmpty(param.getEmail())) {
      userEntity.setEmail(param.getEmail());
      userEntity.setEmailVerified(Boolean.TRUE);
    }
    if (StringUtils.isNotEmpty(param.getPhone())) {
      userEntity.setPhone(getPhoneNumber(param.getPhone()));
      userEntity.setPhoneAreaCode(getPhoneAreaCode(param.getPhone()));
    }
    userEntity.setFullName(param.getFullName());
    userEntity.setNickName(param.getNickName());
    userEntity.setAvatar(param.getAvatar());
    userEntity.setStatus(param.getStatus());
    userEntity.setExpireDate(param.getExpireDate());
    return userEntity;
  }

  public UserResult entityConvertToUserResult(UserEntity user, UserDetailEntity detail) {
    if (user == null) {
      return null;
    }
    UserResult result = new UserResult();
    result.setId(user.getId());
    result.setUsername(user.getUsername());
    result.setUserType(
        user.getUserType() == null ? null : user.getUserType().getType());
    result.setEmail(user.getEmail());
    result.setAvatar(user.getAvatar());
    result.setStatus(user.getStatus() == null ? null : user.getStatus().getCode());
    result.setFullName(user.getFullName());
    result.setNickName(user.getNickName());
    result.setAuthTotal(user.getAuthTotal() == null ? "0" : String.valueOf(user.getAuthTotal()));
    result.setLastAuthIp(user.getLastAuthIp());
    result.setLastAuthTime(user.getLastAuthTime());
    result.setDataOrigin(user.getDataOrigin());
    result.setPhoneVerified(user.getPhoneVerified());
    result.setEmailVerified(user.getEmailVerified());
    result.setExternalId(user.getExternalId());
    result.setExpireDate(user.getExpireDate());
    result.setCreateTime(user.getCreateTime());
    result.setUpdateTime(user.getUpdateTime());
    result.setRemark(user.getRemark());
    if (detail != null) {
      result.setIdCard(detail.getIdCard());
      result.setAddress(detail.getAddress());
    }
    return result;
  }

  public UserDetailEntity userUpdateParamConvertToUserDetailsEntity(UserUpdateParam param) {
    if (param == null) {
      return null;
    }
    UserDetailEntity entity = new UserDetailEntity();
    entity.setUserId(param.getId());
    entity.setIdCard(param.getIdCard());
    entity.setAddress(param.getAddress());
    return entity;
  }

  public UserDetailEntity userCreateParamConvertToUserDetailEntity(UserCreateParam param) {
    if (param == null) {
      return null;
    }
    return new UserDetailEntity();
  }

  public Page<UserLoginAuditListResult> documentConvertToAuditListResult(
      Page<AuditDocument> audits) {
    List<UserLoginAuditListResult> list = new ArrayList<>();
    audits
        .getList()
        .forEach(
            document -> {
              UserLoginAuditListResult result = new UserLoginAuditListResult();
              result.setId(document.getId());

              EventType eventType = EventType.getType(document.getEvent().getType());
              if (EventType.APP_SSO.equals(eventType)) {
                result.setAppName(getAppName(document.getTargets().get(0).getId()));
              }
              if (EventType.LOGIN_PORTAL.equals(eventType)) {
                result.setAppName(TargetType.PORTAL.getDesc());
              }
              if (EventType.LOGIN_MGT.equals(eventType)) {
                result.setAppName(TargetType.MGT.getDesc());
              }

              AuditUserAgentDocument userAgent = document.getUserAgent();
              AuditGeoLocationDocument geoLocation = document.getGeoLocation();
              result.setEventTime(
                  LocalDateTime.ofInstant(document.getEvent().getTime(), ZoneId.systemDefault()));
              if (geoLocation != null) {
                result.setClientIp(geoLocation.getIp());
                result.setLocation(geoLocation.getCityName());
              }
              if (userAgent != null) {
                result.setBrowser(userAgent.getBrowser());
                result.setPlatform(userAgent.getPlatform() + " " + userAgent.getPlatformVersion());
              }
              result.setEventStatus(EventStatus.getType(document.getEvent().getStatus()));
              list.add(result);
            });

    Page<UserLoginAuditListResult> result = new Page<>();
    result.setPagination(audits.getPagination());
    result.setList(list);
    return result;
  }

  public UserListResult userPoConvertToUserListResult(UserPO po) {
    if (po == null) {
      return null;
    }
    UserListResult result = new UserListResult();
    result.setId(po.getId());
    result.setUsername(po.getUsername());
    result.setFullName(po.getFullName());
    result.setEmail(po.getEmail());
    result.setAvatar(po.getAvatar());
    result.setStatus(po.getStatus() == null ? null : po.getStatus().getCode());
    result.setUserType(po.getUserType() == null ? null : po.getUserType().getType());
    result.setEmailVerified(po.getEmailVerified());
    result.setPhoneVerified(po.getPhoneVerified());
    result.setAuthTotal(po.getAuthTotal() == null ? 0L : po.getAuthTotal());
    result.setDataOrigin(po.getDataOrigin());
    result.setLastAuthTime(po.getLastAuthTime());
    result.setOrgDisplayPath(po.getOrgDisplayPath());
    result.setLastUpdatePasswordTime(po.getLastUpdatePasswordTime());
    return result;
  }

  private String getAppName(String targetId) {
    if (!StringUtils.isNotEmpty(targetId)) {
      return null;
    }
    AppRepository repository = ApplicationContextHelp.getBean(AppRepository.class);
    AppEntity app = repository.findById(targetId).orElse(new AppEntity());
    return app.getName();
  }

  public BatchUserResult entityConvertToBatchGetUserResult(UserEntity user) {
    if (user == null) {
      return null;
    }
    BatchUserResult result = new BatchUserResult();
    result.setId(user.getId());
    result.setUsername(user.getUsername());
    result.setUserType(
        user.getUserType() == null ? null : user.getUserType().getType());
    result.setEmail(user.getEmail());
    result.setAvatar(user.getAvatar());
    result.setStatus(user.getStatus() == null ? null : user.getStatus().getCode());
    result.setFullName(user.getFullName());
    result.setNickName(user.getNickName());
    result.setAuthTotal(user.getAuthTotal() == null ? "0" : String.valueOf(user.getAuthTotal()));
    result.setLastAuthIp(user.getLastAuthIp());
    result.setLastAuthTime(user.getLastAuthTime());
    result.setDataOrigin(user.getDataOrigin());
    result.setPhoneVerified(user.getPhoneVerified());
    result.setEmailVerified(user.getEmailVerified());
    result.setExternalId(user.getExternalId());
    result.setExpireDate(user.getExpireDate());
    result.setCreateTime(user.getCreateTime());
    result.setUpdateTime(user.getUpdateTime());
    result.setRemark(user.getRemark());
    return result;
  }

  public List<BatchUserResult> entityConvertToBatchGetUserResult(List<UserEntity> list) {
    return list.stream().map(this::entityConvertToBatchGetUserResult).toList();
  }
}
