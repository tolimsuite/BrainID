package cn.tolim.brainid.communal.repository.identitysource;

import cn.tolim.brainid.communal.entity.identitysource.IdentitySourceEventRecordEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

@Repository
public interface IdentitySourceEventRecordRepository
    extends JpaRepository<IdentitySourceEventRecordEntity, String>,
        JpaSpecificationExecutor<IdentitySourceEventRecordEntity>,
        IdentitySourceEventRecordRepositoryCustomized {}
