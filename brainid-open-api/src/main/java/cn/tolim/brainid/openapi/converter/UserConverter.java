package cn.tolim.brainid.openapi.converter;

import static cn.tolim.brainid.support.util.PhoneUtils.getPhoneAreaCode;
import static cn.tolim.brainid.support.util.PhoneUtils.getPhoneNumber;

import cn.tolim.brainid.communal.entity.account.UserDetailEntity;
import cn.tolim.brainid.communal.entity.account.UserEntity;
import cn.tolim.brainid.communal.entity.account.po.UserPO;
import cn.tolim.brainid.communal.enums.UserStatus;
import cn.tolim.brainid.openapi.pojo.result.UserListResult;
import cn.tolim.brainid.openapi.pojo.result.UserResult;
import cn.tolim.brainid.openapi.pojo.save.UserCreateParam;
import cn.tolim.brainid.openapi.pojo.update.UserUpdateParam;
import cn.tolim.brainid.support.context.ApplicationContextHelp;
import cn.tolim.brainid.support.repository.page.domain.Page;
import cn.tolim.brainid.support.security.userdetails.DataOrigin;
import cn.tolim.brainid.support.security.userdetails.UserType;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;

@Component
public class UserConverter {

  private static final String RANDOM_AVATAR = "https://joeschmoe.io/api/v1/random";

  public Page<UserListResult> userPoConvertToUserListResult(
      org.springframework.data.domain.Page<UserPO> page) {
    Page<UserListResult> result = new Page<>();
    if (!CollectionUtils.isEmpty(page.getContent())) {
      List<UserListResult> list = new ArrayList<>();
      for (UserPO user : page.getContent()) {
        UserListResult userListResult = userPoConvertToUserListResult(user);
        if (StringUtils.hasText(user.getPhone())) {
          userListResult.setPhone(
              (StringUtils.hasText(user.getPhoneAreaCode()) ? "+" + user.getPhoneAreaCode() : "")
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
    if (StringUtils.hasText(param.getEmail())) {
      userEntity.setEmail(param.getEmail());
      userEntity.setEmailVerified(Boolean.TRUE);
    }
    if (StringUtils.hasText(param.getPhone())) {
      userEntity.setPhone(getPhoneNumber(param.getPhone()));
      userEntity.setPhoneVerified(Boolean.TRUE);
      userEntity.setPhoneAreaCode(getPhoneAreaCode(param.getPhone()));
    }
    userEntity.setFullName(param.getFullName());
    userEntity.setNickName(param.getNickName());
    userEntity.setLastUpdatePasswordTime(LocalDateTime.now());
    userEntity.setStatus(UserStatus.ENABLED);
    userEntity.setAvatar(RANDOM_AVATAR);
    userEntity.setDataOrigin(DataOrigin.INPUT.getType());
    userEntity.setExpireDate(
        Objects.isNull(param.getExpireDate()) ? LocalDate.of(2116, 12, 31) : param.getExpireDate());
    userEntity.setAuthTotal(0L);
    userEntity.setPassword(
        ApplicationContextHelp.getBean(PasswordEncoder.class).encode(param.getPassword()));
    return userEntity;
  }

  public UserEntity userUpdateParamConvertToUserEntity(UserUpdateParam param) {
    if (param == null) {
      return null;
    }
    UserEntity userEntity = new UserEntity();
    if (param.getId() != null) {
      userEntity.setId(param.getId());
    }
    userEntity.setRemark(param.getRemark());
    if (StringUtils.hasText(param.getEmail())) {
      userEntity.setEmail(param.getEmail());
      userEntity.setEmailVerified(Boolean.TRUE);
    }
    if (StringUtils.hasText(param.getPhone())) {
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
    result.setDataOrigin(user.getDataOrigin());
    result.setEmailVerified(user.getEmailVerified());
    result.setPhoneVerified(user.getPhoneVerified());
    result.setExpireDate(user.getExpireDate());
    result.setRemark(user.getRemark());
    result.setCreateTime(user.getCreateTime());
    result.setExternalId(user.getExternalId());
    result.setUpdateTime(user.getUpdateTime());
    result.setStatus(user.getStatus() == null ? null : user.getStatus().getCode());
    result.setAvatar(user.getAvatar());
    result.setEmail(user.getEmail());
    result.setNickName(user.getNickName());
    result.setLastAuthIp(user.getLastAuthIp());
    result.setLastAuthTime(user.getLastAuthTime());
    result.setFullName(user.getFullName());
    result.setAuthTotal(user.getAuthTotal() == null ? "0" : String.valueOf(user.getAuthTotal()));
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
    UserDetailEntity detail = new UserDetailEntity();
    detail.setUserId(param.getId());
    detail.setIdCard(param.getIdCard());
    detail.setAddress(param.getAddress());
    return detail;
  }

  public UserDetailEntity userCreateParamConvertToUserDetailEntity(UserCreateParam param) {
    return param == null ? null : new UserDetailEntity();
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
    result.setEmailVerified(po.getEmailVerified());
    result.setPhoneVerified(po.getPhoneVerified());
    result.setAuthTotal(po.getAuthTotal() == null ? 0L : po.getAuthTotal());
    result.setDataOrigin(po.getDataOrigin());
    result.setLastAuthTime(po.getLastAuthTime());
    result.setOrgDisplayPath(po.getOrgDisplayPath());
    result.setLastUpdatePasswordTime(po.getLastUpdatePasswordTime());
    return result;
  }
}
