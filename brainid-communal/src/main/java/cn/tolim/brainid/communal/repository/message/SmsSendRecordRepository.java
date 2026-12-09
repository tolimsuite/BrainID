package cn.tolim.brainid.communal.repository.message;

import cn.tolim.brainid.communal.entity.message.SmsSendRecordEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface SmsSendRecordRepository extends JpaRepository<SmsSendRecordEntity, String> {}
