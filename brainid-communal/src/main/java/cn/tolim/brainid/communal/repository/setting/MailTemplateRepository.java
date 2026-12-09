package cn.tolim.brainid.communal.repository.setting;

import cn.tolim.brainid.communal.entity.setting.MailTemplateEntity;
import cn.tolim.brainid.communal.enums.MailType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public interface MailTemplateRepository extends JpaRepository<MailTemplateEntity, Long> {

  MailTemplateEntity findByType(@Param("type") MailType type);

  @Modifying
  @Transactional(rollbackFor = Exception.class)
  void deleteByType(@Param("type") MailType type);
}
