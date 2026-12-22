package cn.tolim.brainid.communal.repository.authn;

import cn.tolim.brainid.communal.entity.authn.AuthenticationPolicyRegionEntity;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface AuthenticationPolicyRegionRepository
    extends JpaRepository<AuthenticationPolicyRegionEntity, String> {

  List<AuthenticationPolicyRegionEntity> findAllByPolicyIdIn(Collection<String> policyIds);

  List<AuthenticationPolicyRegionEntity> findAllByPolicyId(String policyId);
}
