package cn.tolim.brainid.core.configuration;

import cn.tolim.brainid.communal.constant.ConfigBeanNameConstants;
import cn.tolim.brainid.communal.repository.account.UserHistoryPasswordRepository;
import cn.tolim.brainid.communal.repository.account.UserRepository;
import cn.tolim.brainid.communal.repository.setting.SettingRepository;
import cn.tolim.brainid.core.security.password.manager.DefaultPasswordPolicyManager;
import cn.tolim.brainid.support.security.password.PasswordPolicyManager;
import cn.tolim.brainid.support.security.password.generator.DefaultPasswordGenerator;
import cn.tolim.brainid.support.security.password.weak.DefaultPasswordWeakLibImpl;
import cn.tolim.brainid.support.security.password.weak.PasswordWeakLib;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration
public class PasswordConfiguration {

  @Bean
  public PasswordEncoder passwordEncoder() {
    return PasswordEncoderFactories.createDelegatingPasswordEncoder();
  }

  @Bean(ConfigBeanNameConstants.DEFAULT_PASSWORD_POLICY_MANAGER)
  @RefreshScope
  public PasswordPolicyManager passwordPolicyManager(
      UserRepository userRepository,
      UserHistoryPasswordRepository userHistoryPasswordRepository,
      SettingRepository settingRepository,
      PasswordWeakLib passwordWeakLib,
      PasswordEncoder passwordEncoder) {
    return new DefaultPasswordPolicyManager(
        userRepository,
        userHistoryPasswordRepository,
        settingRepository,
        passwordWeakLib,
        passwordEncoder);
  }

  @Bean
  public DefaultPasswordGenerator defaultPasswordGenerator() {
    return new DefaultPasswordGenerator();
  }

  @Bean
  public PasswordWeakLib passwordWeakLib() {
    return new DefaultPasswordWeakLibImpl();
  }
}
