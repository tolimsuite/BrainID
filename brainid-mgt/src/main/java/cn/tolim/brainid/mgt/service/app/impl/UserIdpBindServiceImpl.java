package cn.tolim.brainid.mgt.service.app.impl;

import cn.tolim.brainid.audit.context.AuditContext;
import cn.tolim.brainid.audit.entity.Target;
import cn.tolim.brainid.audit.enums.TargetType;
import cn.tolim.brainid.communal.entity.account.po.UserIdpBindPO;
import cn.tolim.brainid.communal.repository.account.UserIdpRepository;
import cn.tolim.brainid.mgt.converter.app.UserIdpBindConverter;
import cn.tolim.brainid.mgt.pojo.result.app.UserIdpBindListResult;
import cn.tolim.brainid.mgt.service.app.UserIdpBindService;
import cn.tolim.brainid.support.exception.BrainIdException;
import cn.tolim.brainid.support.i18n.Messages;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Slf4j
@AllArgsConstructor
public class UserIdpBindServiceImpl implements UserIdpBindService {
  @Override
  @Transactional(rollbackFor = Exception.class)
  public Boolean unbindUserIdpBind(String id) {
    Optional<UserIdpBindPO> optional = userIdpRepository.selectById(id);

    if (optional.isEmpty()) {
      AuditContext.setContent(
          Messages.get("error.mgt.user_idp_bind.unbind_failed_not_found"));
      log.warn(AuditContext.getContent());
      throw new BrainIdException(AuditContext.getContent());
    }
    UserIdpBindPO bind = optional.get();
    userIdpRepository.deleteById(id);

    List<Target> targets = new ArrayList<>();
    targets.add(
        Target.builder()
            .id(bind.getUserId())
            .name(bind.getUserName())
            .type(TargetType.USER)
            .build());
    targets.add(
        Target.builder()
            .id(bind.getIdpId())
            .name(bind.getIdpName())
            .type(TargetType.IDENTITY_PROVIDER)
            .build());
    AuditContext.setTarget(targets);

    return true;
  }

  @Override
  public List<UserIdpBindListResult> getUserIdpBindList(String userId) {

    return userIdpBindConverter.userIdpBindEntityConvertToUserIdpBindListResult(
        userIdpRepository.getUserIdpBindList(userId));
  }

  private final UserIdpBindConverter userIdpBindConverter;

  private final UserIdpRepository userIdpRepository;
}
