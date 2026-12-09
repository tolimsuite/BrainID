package cn.tolim.brainid.mgt.initializer;

import static cn.tolim.brainid.support.constant.BrainIdConstants.DEFAULT_ADMIN_USERNAME;
import static cn.tolim.brainid.support.constant.BrainIdConstants.ROOT_NODE;

import cn.tolim.brainid.communal.entity.account.OrganizationMemberEntity;
import cn.tolim.brainid.communal.entity.setting.AdministratorEntity;
import cn.tolim.brainid.communal.enums.UserStatus;
import cn.tolim.brainid.communal.repository.account.OrganizationMemberRepository;
import cn.tolim.brainid.communal.repository.setting.AdministratorRepository;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.util.AlternativeJdkIdGenerator;
import org.springframework.util.StringUtils;

@Component
public class DefaultAdministratorInitializer extends AbstractSystemInitializer {

  private static final Logger logger =
      LoggerFactory.getLogger(DefaultAdministratorInitializer.class);
  private static final String DIR_NAME = ".brainid";
  private static final String USER_HOME = "user.home";
  private static final String INITIAL_PASSWORD_VALUE_NAME = "initial.password.value";
  private static final String INITIAL_PASSWORD_TYPE_NAME = "initial.password.type";
  private static final String INITIAL_PASSWORD_DEFAULT = "brainid.cn";

  @Override
  public void init() {
    try {
      Optional<AdministratorEntity> optional =
          administratorRepository.findByUsername(DEFAULT_ADMIN_USERNAME);
      if (optional.isPresent()) {
        return;
      }
      String initPassword;
      String passwordType = System.getProperty(INITIAL_PASSWORD_TYPE_NAME);
      if (StringUtils.hasText(passwordType) && "generate".equals(passwordType)) {
        initPassword =
            idGenerator.generateId().toString().replace("-", "").toLowerCase(Locale.ENGLISH);
      } else {
        String passwordInitial = System.getProperty(INITIAL_PASSWORD_VALUE_NAME);
        initPassword =
            StringUtils.hasText(passwordInitial) ? passwordInitial : INITIAL_PASSWORD_DEFAULT;
      }
      String initialAdminPasswordFilePath = getInitialAdminPasswordFilePath();
      Path passwordFile = Path.of(initialAdminPasswordFilePath);
      Files.createDirectories(passwordFile.getParent());
      Files.writeString(passwordFile, initPassword, StandardCharsets.UTF_8);
      logger.info(
          "MGT initialization created the default administrator. The initial password was written"
              + " to {}",
          initialAdminPasswordFilePath);
      AdministratorEntity administrator = new AdministratorEntity();
      administrator.setUsername(DEFAULT_ADMIN_USERNAME);
      administrator.setFullName("Administrator");
      administrator.setPassword(passwordEncoder.encode(initPassword));
      administrator.setStatus(UserStatus.ENABLED);
      administrator.setNeedChangePassword(true);
      administrator.setRemark(
          "This administrator is automatically created during system initialization.");
      administratorRepository.save(administrator);
      OrganizationMemberEntity member = new OrganizationMemberEntity();
      member.setOrgId(ROOT_NODE);
      member.setUserId(administrator.getId());
      organizationMemberRepository.save(member);
    } catch (Exception e) {
      throw new InitializationException(e);
    }
  }

  public static String addSeparator(String dir) {
    if (!dir.endsWith(File.separator)) {
      dir += File.separator;
    }
    return dir;
  }

  public static String getInitialAdminPasswordFilePath() {
    return addSeparator(System.getProperty(USER_HOME))
        + DIR_NAME
        + File.separator
        + "secrets"
        + File.separator
        + "initialAdminPassword";
  }

  @Override
  public int getOrder() {
    return 3;
  }

  private final AlternativeJdkIdGenerator idGenerator = new AlternativeJdkIdGenerator();

  private final OrganizationMemberRepository organizationMemberRepository;

  private final AdministratorRepository administratorRepository;

  private final PasswordEncoder passwordEncoder;

  public DefaultAdministratorInitializer(
      OrganizationMemberRepository organizationMemberRepository,
      AdministratorRepository administratorRepository,
      PasswordEncoder passwordEncoder) {
    this.organizationMemberRepository = organizationMemberRepository;
    this.administratorRepository = administratorRepository;
    this.passwordEncoder = passwordEncoder;
  }
}
