package cn.tolim.brainid.communal.repository.account;

import cn.tolim.brainid.communal.entity.account.ThirdPartyUserEntity;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface ThirdPartyUserRepository extends JpaRepository<ThirdPartyUserEntity, String> {

  Optional<ThirdPartyUserEntity> findByOpenIdAndIdpId(String openId, String idpId);
}
