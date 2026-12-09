package cn.tolim.brainid.audit.search;

import cn.tolim.brainid.audit.document.AuditDocument;
import cn.tolim.brainid.audit.endpoint.pojo.AuditListQuery;
import cn.tolim.brainid.audit.endpoint.pojo.AuditListResult;
import cn.tolim.brainid.audit.enums.AuditTimeInterval;
import cn.tolim.brainid.audit.event.type.EventType;
import cn.tolim.brainid.audit.repository.result.AuditStatisticsResult;
import cn.tolim.brainid.audit.repository.result.AuthnQuantityResult;
import cn.tolim.brainid.support.repository.page.domain.Page;
import cn.tolim.brainid.support.repository.page.domain.PageModel;
import java.time.LocalDateTime;
import java.util.List;

public interface AuditSearchService {

  Page<AuditListResult> getAuditList(AuditListQuery query, PageModel page);

  Page<AuditDocument> findUserLoginAudits(String userId, PageModel page);

  long countByTypeAndTime(EventType type, LocalDateTime startTime, LocalDateTime endTime);

  List<AuditStatisticsResult> authnHotProvider(
      List<EventType> types, LocalDateTime startTime, LocalDateTime endTime);

  List<AuthnQuantityResult> authnQuantity(
      List<EventType> types,
      LocalDateTime startTime,
      LocalDateTime endTime,
      AuditTimeInterval interval);

  List<AuditStatisticsResult> appVisitRank(
      EventType type, LocalDateTime startTime, LocalDateTime endTime);

  List<AuditStatisticsResult> authnZone(
      List<EventType> types, LocalDateTime startTime, LocalDateTime endTime);
}