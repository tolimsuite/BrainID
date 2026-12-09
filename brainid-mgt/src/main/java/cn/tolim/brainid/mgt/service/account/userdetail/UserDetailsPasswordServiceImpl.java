package cn.tolim.brainid.mgt.service.account.userdetail;

import cn.tolim.brainid.communal.repository.setting.AdministratorRepository;
import java.time.LocalDateTime;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsPasswordService;
import org.springframework.stereotype.Service;

@Service
public class UserDetailsPasswordServiceImpl implements UserDetailsPasswordService {

  @Override
  public UserDetails updatePassword(UserDetails user, String newPassword) {
    administratorRepository.updatePassword(
        ((cn.tolim.brainid.support.security.userdetails.UserDetails) user).getId(),
        newPassword,
        LocalDateTime.now());
    return user;
  }

  private final AdministratorRepository administratorRepository;

  public UserDetailsPasswordServiceImpl(AdministratorRepository administratorRepository) {
    this.administratorRepository = administratorRepository;
  }
}
