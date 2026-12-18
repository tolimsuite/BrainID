package cn.tolim.brainid.communal.repository.account;

import cn.tolim.brainid.communal.entity.account.UserHistoryPasswordEntity;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface UserHistoryPasswordRepository
  extends JpaRepository<UserHistoryPasswordEntity, String> {

  List<UserHistoryPasswordEntity> findAllByUserId(String userId);
}
