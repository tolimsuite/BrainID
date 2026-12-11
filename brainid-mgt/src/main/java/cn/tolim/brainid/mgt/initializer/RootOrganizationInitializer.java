package cn.tolim.brainid.mgt.initializer;

import static cn.tolim.brainid.support.constant.BrainIdConstants.*;
import static cn.tolim.brainid.support.security.userdetails.DataOrigin.INPUT;

import cn.tolim.brainid.communal.entity.account.OrganizationEntity;
import cn.tolim.brainid.communal.enums.account.OrganizationType;
import cn.tolim.brainid.communal.repository.account.OrganizationRepository;
import cn.tolim.brainid.support.i18n.Messages;
import com.google.common.collect.Lists;
import java.time.LocalDateTime;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class RootOrganizationInitializer extends AbstractSystemInitializer {

  private final Logger logger = LoggerFactory.getLogger(RootOrganizationInitializer.class);

  @Override
  @Transactional(rollbackFor = Exception.class)
  public void init() throws InitializationException {

    Optional<OrganizationEntity> optional = organizationRepository.findById(ROOT_NODE);
    if (optional.isEmpty()) {
      logger.info(Messages.get("log.mgt.initializer.root_organization"));
      OrganizationEntity organization = new OrganizationEntity();
      organization.setId(ROOT_NODE);
      organization.setName(ROOT_DEPT_NAME);
      organization.setCode(ROOT_NODE);
      organization.setPath(PATH_SEPARATOR + ROOT_NODE);
      organization.setDisplayPath(PATH_SEPARATOR + ROOT_DEPT_NAME);
      organization.setDataOrigin(INPUT.getType());
      organization.setType(OrganizationType.GROUP);
      organization.setLeaf(false);
      organization.setEnabled(true);
      organization.setOrder(0L);
      organization.setCreateBy(
          cn.tolim.brainid.support.constant.BrainIdConstants.SYSTEM_DEFAULT_USER_NAME);
      organization.setCreateTime(LocalDateTime.now());
      organization.setUpdateBy(
          cn.tolim.brainid.support.constant.BrainIdConstants.SYSTEM_DEFAULT_USER_NAME);
      organization.setUpdateTime(LocalDateTime.now());
      organization.setRemark("Root organization");
      organizationRepository.batchSave(Lists.newArrayList(organization));
    }
  }

  @Override
  public int getOrder() {
    return 1;
  }

  private final OrganizationRepository organizationRepository;

  public RootOrganizationInitializer(OrganizationRepository organizationRepository) {
    this.organizationRepository = organizationRepository;
  }
}
