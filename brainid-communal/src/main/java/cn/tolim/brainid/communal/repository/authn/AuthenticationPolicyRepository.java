package cn.tolim.brainid.communal.repository.authn;

import cn.tolim.brainid.communal.entity.authn.AuthenticationPolicyEntity;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

@Repository
public interface AuthenticationPolicyRepository
    extends JpaRepository<AuthenticationPolicyEntity, String>,
        JpaSpecificationExecutor<AuthenticationPolicyEntity> {

  List<AuthenticationPolicyEntity> findByEnabledIsTrueOrderByPriorityAscCreateTimeAsc();
}
