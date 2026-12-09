package cn.tolim.brainid.communal.repository.message;

import cn.tolim.brainid.communal.entity.message.MailSendRecordEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface MailSendRecordRepository extends JpaRepository<MailSendRecordEntity, String> {}
