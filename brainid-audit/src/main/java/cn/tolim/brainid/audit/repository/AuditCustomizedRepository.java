package cn.tolim.brainid.audit.repository;

import cn.tolim.brainid.audit.event.type.EventType;
import cn.tolim.brainid.audit.repository.result.AuditStatisticsResult;
import cn.tolim.brainid.audit.repository.result.AuthnQuantityResult;
import java.time.LocalDateTime;
import java.util.List;

public interface AuditCustomizedRepository {

  List<AuditStatisticsResult> authnHotProvider(
      List<EventType> types, LocalDateTime startTime, LocalDateTime endTime);

  List<AuthnQuantityResult> authnQuantity(
      List<EventType> types, LocalDateTime startTime, LocalDateTime endTime, String dateFormat);

  List<AuditStatisticsResult> appVisitRank(
      EventType type, LocalDateTime startTime, LocalDateTime endTime);

  List<AuditStatisticsResult> authnZone(
      List<EventType> types, LocalDateTime startTime, LocalDateTime endTime);
}
