package cn.tolim.brainid.portal.service;

import cn.tolim.brainid.communal.entity.account.UserEntity;
import cn.tolim.brainid.support.security.userdetails.UserDetails;
import java.util.Optional;

public interface UserService {

  UserDetails getUserDetails(String userId);

  UserDetails getUserDetails(UserEntity user);

  Optional<UserEntity> findByUsernameOrPhoneOrEmail(String keyword);
}
