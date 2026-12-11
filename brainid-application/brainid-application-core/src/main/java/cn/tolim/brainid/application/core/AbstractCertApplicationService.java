package cn.tolim.brainid.application.core;

import static cn.tolim.brainid.support.util.CertUtils.buildX500Principal;
import static cn.tolim.brainid.support.util.CertUtils.encodePem;
import static cn.tolim.brainid.support.util.RsaUtils.getKeys;

import cn.tolim.brainid.communal.entity.app.AppCertEntity;
import cn.tolim.brainid.communal.enums.app.AppCertUsingType;
import cn.tolim.brainid.communal.exception.app.AppCreateCertException;
import cn.tolim.brainid.communal.repository.app.*;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.util.CertUtils;
import cn.tolim.brainid.support.util.RsaUtils;
import java.math.BigInteger;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Date;
import javax.security.auth.x500.X500Principal;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.util.AlternativeJdkIdGenerator;
import org.springframework.util.IdGenerator;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

public abstract class AbstractCertApplicationService extends AbstractApplicationService {
  private final Logger logger = LoggerFactory.getLogger(AbstractCertApplicationService.class);
  protected final ObjectMapper mapper = JsonMapper.builder().build();

  public void createCertificate(String appId, String appCode, AppCertUsingType usingType) {
    try {
      AppCertEntity config = new AppCertEntity();
      config.setAppId(appId);

      config.setKeyLong(2048);

      config.setSignAlgo("SHA256WITHRSA");
      RsaUtils.RsaResult keys = getKeys(config.getKeyLong());
      X500Principal x500Name =
          buildX500Principal("app_" + appCode, "BrainID", "Jinan", "Shandong", "CN", "Identity");

      config.setIssuer(x500Name.getName());

      config.setSubject(x500Name.getName());

      LocalDateTime localDateTime = LocalDateTime.now();

      config.setSerial(BigInteger.valueOf(System.currentTimeMillis()));

      Date notBefore = Date.from(localDateTime.atZone(ZoneId.systemDefault()).toInstant());
      config.setBeginDate(notBefore.toInstant().atZone(ZoneId.systemDefault()).toLocalDateTime());

      Date notAfter =
          Date.from(localDateTime.plusYears(10).atZone(ZoneId.systemDefault()).toInstant());
      config.setEndDate(notAfter.toInstant().atZone(ZoneId.systemDefault()).toLocalDateTime());

      config.setValidity((int) ((notAfter.getTime() - notBefore.getTime()) / 1000 / 3600 / 24));

      String certificate =
          CertUtils.getCertificate(
              x500Name,
              x500Name,
              config.getSerial(),
              notBefore,
              notAfter,
              keys.getPublicKey(),
              keys.getPrivateKey());

      config.setPrivateKey(encodePem(keys.getPrivateKey()));

      config.setPublicKey(encodePem(keys.getPublicKey()));

      config.setCert(certificate);

      config.setUsingType(usingType);
      appCertRepository.save(config);
    } catch (Exception e) {
      logger.error(Messages.get("log.application.cert.create_failed"), e);
      throw new AppCreateCertException();
    }
  }

  protected final AppCertRepository appCertRepository;

  protected final AppAccessPolicyRepository appAccessPolicyRepository;

  protected final IdGenerator idGenerator;

  protected AbstractCertApplicationService(
      AppCertRepository appCertRepository,
      AppGroupAssociationRepository appGroupAssociationRepository,
      AppAccountRepository appAccountRepository,
      AppAccessPolicyRepository appAccessPolicyRepository,
      AppRepository appRepository) {
    super(appAccountRepository, appGroupAssociationRepository, appRepository);
    this.appCertRepository = appCertRepository;
    this.appAccessPolicyRepository = appAccessPolicyRepository;
    this.idGenerator = new AlternativeJdkIdGenerator();
  }
}
