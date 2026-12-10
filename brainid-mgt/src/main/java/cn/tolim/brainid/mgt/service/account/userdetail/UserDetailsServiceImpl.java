package cn.tolim.brainid.mgt.service.account.userdetail;

import cn.tolim.brainid.communal.entity.account.UserEntity;
import cn.tolim.brainid.mgt.service.setting.AdministratorService;
import cn.tolim.brainid.support.security.userdetails.UserDetails;
import cn.tolim.brainid.support.security.userdetails.UserType;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Component;

@Component(value = "userDetailsService")
public class UserDetailsServiceImpl implements UserDetailsService {

  private final Logger logger = LoggerFactory.getLogger(UserDetailsServiceImpl.class);

  @Override
  public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
    Optional<UserEntity> optional = administratorService.findByUsernameOrPhoneOrEmail(username);

    if (optional.isEmpty()
        || optional.get().getUserType() == null
        || !UserType.ADMIN.equals(optional.get().getUserType())) {
      // The console admits administrator identities only; keep the failure indistinguishable.
      logger.info("No administrator found for the supplied login identifier");
      throw new UsernameNotFoundException("Invalid username or password");
    }
    UserEntity administrator = optional.get();

    if (administrator.isLocked()) {
      logger.info("Administrator ID [{}] is locked", administrator.getId());
    }

    if (administrator.isDisabled()) {
      logger.info("Administrator ID [{}] is disabled", administrator.getId());
    }
    return administratorService.getUserDetails(administrator);
  }

  private final AdministratorService administratorService;

  public UserDetailsServiceImpl(AdministratorService administratorService) {
    this.administratorService = administratorService;
  }
}
