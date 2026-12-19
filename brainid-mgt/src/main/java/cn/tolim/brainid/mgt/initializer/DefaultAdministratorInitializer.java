package cn.tolim.brainid.mgt.initializer;

import static cn.tolim.brainid.support.constant.BrainIdConstants.DEFAULT_ADMIN_USERNAME;
import static cn.tolim.brainid.support.constant.BrainIdConstants.ROOT_NODE;

import cn.tolim.brainid.communal.entity.account.OrganizationMemberEntity;
import cn.tolim.brainid.communal.entity.account.UserEntity;
import cn.tolim.brainid.communal.enums.UserStatus;
import cn.tolim.brainid.communal.repository.account.OrganizationMemberRepository;
import cn.tolim.brainid.communal.repository.account.UserRepository;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.security.userdetails.DataOrigin;
import cn.tolim.brainid.support.security.userdetails.UserType;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFileAttributeView;
import java.nio.file.attribute.PosixFilePermissions;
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
  private static final String INITIAL_PASSWORD_TYPE_VALUE = "value";

  @Override
  public void init() {
    try {
      Optional<UserEntity> optional =
          userRepository.findByUsername(DEFAULT_ADMIN_USERNAME);
      if (optional.isPresent()) {
        return;
      }
      String initPassword;
      String passwordType = System.getProperty(INITIAL_PASSWORD_TYPE_NAME);
      if (INITIAL_PASSWORD_TYPE_VALUE.equals(passwordType)) {
        String passwordInitial = System.getProperty(INITIAL_PASSWORD_VALUE_NAME);
        if (!StringUtils.hasText(passwordInitial)) {
          throw new IllegalStateException(
              Messages.get("error.mgt.initializer.initial_password_missing"));
        }
        initPassword = passwordInitial;
      } else {
        initPassword =
            idGenerator.generateId().toString().replace("-", "").toLowerCase(Locale.ENGLISH);
      }
      String initialAdminPasswordFilePath = getInitialAdminPasswordFilePath();
      Path passwordFile = Path.of(initialAdminPasswordFilePath);
      writeInitialAdminPassword(passwordFile, initPassword);
      logger.info(
          Messages.get(
              "log.mgt.initializer.default_administrator_created", initialAdminPasswordFilePath));
      UserEntity administrator = new UserEntity();
      administrator.setUsername(DEFAULT_ADMIN_USERNAME);
      administrator.setFullName("Administrator");
      administrator.setPassword(passwordEncoder.encode(initPassword));
      administrator.setUserType(UserType.ADMIN);
      administrator.setDataOrigin(DataOrigin.INPUT.getType());
      administrator.setStatus(UserStatus.ENABLED);
      administrator.setNeedChangePassword(true);
      administrator.setRemark(
          "This administrator is automatically created during system initialization.");
      userRepository.save(administrator);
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

  static void writeInitialAdminPassword(Path passwordFile, String initialPassword)
      throws IOException {
    Path secretsDirectory = passwordFile.getParent();
    Files.createDirectories(secretsDirectory);
    restrictPermissions(secretsDirectory, "rwx------");
    Files.writeString(passwordFile, initialPassword, StandardCharsets.UTF_8);
    restrictPermissions(passwordFile, "rw-------");
  }

  private static void restrictPermissions(Path path, String permissions) throws IOException {
    PosixFileAttributeView attributeView =
        Files.getFileAttributeView(path, PosixFileAttributeView.class);
    if (attributeView != null) {
      attributeView.setPermissions(PosixFilePermissions.fromString(permissions));
    }
  }

  @Override
  public int getOrder() {
    return 3;
  }

  private final AlternativeJdkIdGenerator idGenerator = new AlternativeJdkIdGenerator();

  private final OrganizationMemberRepository organizationMemberRepository;

  private final UserRepository userRepository;

  private final PasswordEncoder passwordEncoder;

  public DefaultAdministratorInitializer(
      OrganizationMemberRepository organizationMemberRepository,
      UserRepository userRepository,
      PasswordEncoder passwordEncoder) {
    this.organizationMemberRepository = organizationMemberRepository;
    this.userRepository = userRepository;
    this.passwordEncoder = passwordEncoder;
  }
}
