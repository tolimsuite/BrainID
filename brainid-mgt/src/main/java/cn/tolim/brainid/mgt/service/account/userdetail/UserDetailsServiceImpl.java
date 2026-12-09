package cn.tolim.brainid.mgt.service.account.userdetail;

import cn.tolim.brainid.communal.entity.setting.AdministratorEntity;
import cn.tolim.brainid.communal.repository.setting.AdministratorRepository;
import cn.tolim.brainid.mgt.service.setting.AdministratorService;
import cn.tolim.brainid.support.security.userdetails.UserDetails;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component(value = "userDetailsService")
public class UserDetailsServiceImpl implements UserDetailsService {

  private final Logger logger = LoggerFactory.getLogger(UserDetailsServiceImpl.class);

  @Override
  public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
    Optional<AdministratorEntity> optional =
        administratorService.findByUsernameOrPhoneOrEmail(username);

    if (optional.isEmpty()) {
      logger.info("No administrator found for the supplied login identifier");
      throw new UsernameNotFoundException("Invalid username or password");
    }
    AdministratorEntity administrator = optional.get();

    if (administrator.isLocked()) {
      logger.info("Administrator ID [{}] is locked", administrator.getId());
    }

    if (administrator.isDisabled()) {
      logger.info("Administrator ID [{}] is disabled", administrator.getId());
    }
    return administratorService.getUserDetails(administrator);
  }

  private final AdministratorRepository administratorRepository;

  private final PasswordEncoder passwordEncoder;

  private final AdministratorService administratorService;

  public UserDetailsServiceImpl(
      AdministratorRepository administratorRepository,
      PasswordEncoder passwordEncoder,
      AdministratorService administratorService) {
    this.administratorRepository = administratorRepository;
    this.passwordEncoder = passwordEncoder;
    this.administratorService = administratorService;
  }
}
