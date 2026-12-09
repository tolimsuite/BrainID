package cn.tolim.brainid.audit.repository;

import cn.tolim.brainid.audit.entity.AuditEntity;
import cn.tolim.brainid.audit.event.type.EventType;
import java.time.LocalDateTime;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface AuditRepository
    extends JpaRepository<AuditEntity, String>,
        AuditCustomizedRepository,
        JpaSpecificationExecutor<AuditEntity> {

  @Query(
      value =
          "SELECT COUNT(*) FROM AuditEntity WHERE eventType = :type AND eventTime BETWEEN"
              + " :startTime AND :endTime")
  Long countByTypeAndTime(
      @Param("type") EventType type,
      @Param("startTime") LocalDateTime startTime,
      @Param("endTime") LocalDateTime endTime);
}
