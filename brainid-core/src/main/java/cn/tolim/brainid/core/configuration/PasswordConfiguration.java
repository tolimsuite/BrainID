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
import java.util.HashMap;
import java.util.Map;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.DelegatingPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.crypto.password.Pbkdf2PasswordEncoder;

@Configuration
public class PasswordConfiguration {

  @Bean
  public PasswordEncoder passwordEncoder() {
    Map<String, PasswordEncoder> encoders = new HashMap<>();
    encoders.put("argon2", Argon2PasswordEncoder.defaultsForSpringSecurity_v5_8());
    encoders.put("bcrypt", new BCryptPasswordEncoder());
    encoders.put("pbkdf2", Pbkdf2PasswordEncoder.defaultsForSpringSecurity_v5_8());
    return new DelegatingPasswordEncoder("argon2", encoders);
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
