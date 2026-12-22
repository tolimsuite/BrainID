package cn.tolim.brainid.communal.repository.authn;

import cn.tolim.brainid.communal.entity.authn.AuthenticationPolicySubjectEntity;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface AuthenticationPolicySubjectRepository
    extends JpaRepository<AuthenticationPolicySubjectEntity, String> {

  List<AuthenticationPolicySubjectEntity> findAllByPolicyIdIn(Collection<String> policyIds);

  List<AuthenticationPolicySubjectEntity> findAllByPolicyId(String policyId);
}
