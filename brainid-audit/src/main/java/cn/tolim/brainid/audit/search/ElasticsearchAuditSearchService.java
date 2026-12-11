package cn.tolim.brainid.audit.search;

import cn.tolim.brainid.audit.constant.AuditIndex;
import cn.tolim.brainid.audit.document.AuditDocument;
import cn.tolim.brainid.audit.endpoint.pojo.AuditListQuery;
import cn.tolim.brainid.audit.endpoint.pojo.AuditListResult;
import cn.tolim.brainid.audit.enums.AuditTimeInterval;
import cn.tolim.brainid.audit.event.type.EventType;
import cn.tolim.brainid.audit.repository.result.AuditStatisticsResult;
import cn.tolim.brainid.audit.repository.result.AuthnQuantityResult;
import cn.tolim.brainid.audit.service.converter.AuditDataConverter;
import cn.tolim.brainid.communal.entity.account.UserEntity;
import cn.tolim.brainid.communal.repository.account.UserRepository;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.repository.page.domain.Page;
import cn.tolim.brainid.support.repository.page.domain.PageModel;
import cn.tolim.brainid.support.security.userdetails.UserDetails;
import cn.tolim.brainid.support.security.userdetails.UserType;
import cn.tolim.brainid.support.security.util.SecurityUtils;
import co.elastic.clients.elasticsearch._types.aggregations.Aggregate;
import co.elastic.clients.elasticsearch._types.aggregations.DateHistogramBucket;
import co.elastic.clients.elasticsearch._types.aggregations.StringTermsBucket;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.data.elasticsearch.client.elc.ElasticsearchAggregations;
import org.springframework.data.elasticsearch.client.elc.NativeQuery;
import org.springframework.data.elasticsearch.core.ElasticsearchOperations;
import org.springframework.data.elasticsearch.core.SearchHit;
import org.springframework.data.elasticsearch.core.SearchHits;
import org.springframework.data.elasticsearch.core.mapping.IndexCoordinates;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
public class ElasticsearchAuditSearchService implements AuditSearchService {

  @Override
  public Page<AuditListResult> getAuditList(AuditListQuery query, PageModel page) {
    UserDetails currentUser = SecurityUtils.getCurrentUser();
    UserType loginUserType = currentUser.getUserType();
    List<String> actorIds = null;
    String actorType = null;

    if (UserType.ADMIN.equals(loginUserType)) {
      actorType = query.getUserType();
      if (StringUtils.hasText(query.getUsername())) {
        List<UserEntity> users =
            userRepository.findByFullNameLike("%" + query.getUsername() + "%");
        if (users.isEmpty()) {
          return emptyPage(page);
        }
        actorIds = users.stream().map(UserEntity::getId).toList();
      } else if (UserType.ADMIN.getType().equals(query.getUserType())) {
        actorIds = List.of(currentUser.getId());
      }
    } else if (UserType.USER.equals(loginUserType)) {
      actorIds = List.of(currentUser.getId());
    }

    NativeQuery nativeQuery =
        AuditQueryFactory.auditListQuery(
            actorIds,
            actorType,
            query.getEventType(),
            query.getEventStatus(),
            query.getStartEventTime(),
            query.getEndEventTime(),
            page);
    return auditDataConverter.searchHitsConvertToAuditListResult(search(nativeQuery), page);
  }

  @Override
  public Page<AuditDocument> findUserLoginAudits(String userId, PageModel page) {
    SearchHits<AuditDocument> hits = search(AuditQueryFactory.userLoginAuditQuery(userId, page));
    Page<AuditDocument> result = new Page<>();
    result.setList(hits.getSearchHits().stream().map(SearchHit::getContent).toList());
    result.setPagination(pagination(hits.getTotalHits(), page));
    return result;
  }

  @Override
  public long countByTypeAndTime(
      EventType type, LocalDateTime startTime, LocalDateTime endTime) {
    return elasticsearchOperations.count(
        AuditQueryFactory.eventCountQuery(type, startTime, endTime),
        AuditDocument.class,
        indexCoordinates());
  }

  @Override
  public List<AuditStatisticsResult> authnHotProvider(
      List<EventType> types, LocalDateTime startTime, LocalDateTime endTime) {
    SearchHits<AuditDocument> hits =
        search(AuditQueryFactory.authnHotProviderQuery(types, startTime, endTime));
    return termsResults(
        requiredAggregation(aggregations(hits), AuditQueryFactory.PROVIDER_AGGREGATION));
  }

  @Override
  public List<AuthnQuantityResult> authnQuantity(
      List<EventType> types,
      LocalDateTime startTime,
      LocalDateTime endTime,
      AuditTimeInterval interval) {
    SearchHits<AuditDocument> hits =
        search(AuditQueryFactory.authnQuantityQuery(types, startTime, endTime, interval));
    Aggregate statusGroup =
        requiredAggregation(
            aggregations(hits), AuditQueryFactory.STATUS_GROUP_AGGREGATION);
    List<AuthnQuantityResult> results = new ArrayList<>();
    for (StringTermsBucket statusBucket : statusGroup.sterms().buckets().array()) {
      String status = statusBucket.key().stringValue();
      Aggregate countAggregate =
          requiredAggregation(
              statusBucket.aggregations(), AuditQueryFactory.STATUS_COUNT_AGGREGATION);
      for (DateHistogramBucket bucket : countAggregate.dateHistogram().buckets().array()) {
        results.add(
            new AuthnQuantityResult(interval.format(bucket.key()), bucket.docCount(), status));
      }
    }
    return results;
  }

  @Override
  public List<AuditStatisticsResult> appVisitRank(
      EventType type, LocalDateTime startTime, LocalDateTime endTime) {
    SearchHits<AuditDocument> hits =
        search(AuditQueryFactory.appVisitRankQuery(type, startTime, endTime));
    return termsResults(requiredAggregation(aggregations(hits), AuditQueryFactory.APP_AGGREGATION));
  }

  @Override
  public List<AuditStatisticsResult> authnZone(
      List<EventType> types, LocalDateTime startTime, LocalDateTime endTime) {
    SearchHits<AuditDocument> hits =
        search(AuditQueryFactory.authnZoneQuery(types, startTime, endTime));
    return termsResults(
        requiredAggregation(aggregations(hits), AuditQueryFactory.ZONE_AGGREGATION));
  }

  private SearchHits<AuditDocument> search(NativeQuery query) {
    return elasticsearchOperations.search(query, AuditDocument.class, indexCoordinates());
  }

  private static IndexCoordinates indexCoordinates() {
    return IndexCoordinates.of(AuditIndex.SEARCH_PATTERN);
  }

  private static Map<String, Aggregate> aggregations(SearchHits<AuditDocument> hits) {
    if (!(hits.getAggregations() instanceof ElasticsearchAggregations aggregations)) {
      throw new IllegalStateException(Messages.get("error.audit.aggregation_results_missing"));
    }
    return aggregations.aggregationsAsMap().entrySet().stream()
        .collect(
            Collectors.toMap(
                Map.Entry::getKey, entry -> entry.getValue().aggregation().getAggregate()));
  }

  private static Aggregate requiredAggregation(Map<String, Aggregate> aggregations, String name) {
    Aggregate aggregate = aggregations.get(name);
    if (aggregate == null) {
      throw new IllegalStateException(Messages.get("error.audit.aggregation_missing", name));
    }
    return aggregate;
  }

  private static List<AuditStatisticsResult> termsResults(Aggregate aggregate) {
    return aggregate.sterms().buckets().array().stream()
        .map(bucket -> new AuditStatisticsResult(bucket.key().stringValue(), bucket.docCount()))
        .toList();
  }

  private static Page.Pagination pagination(long total, PageModel page) {
    int pageSize = page.getPageSize();
    int totalPages = (int) Math.ceil((double) total / pageSize);
    return Page.Pagination.builder()
        .total(total)
        .totalPages(totalPages)
        .current(page.getCurrent() + 1)
        .build();
  }

  private static <T> Page<T> emptyPage(PageModel page) {
    Page<T> result = new Page<>();
    result.setList(List.of());
    result.setPagination(pagination(0, page));
    return result;
  }

  private final ElasticsearchOperations elasticsearchOperations;

  private final AuditDataConverter auditDataConverter;

  private final UserRepository userRepository;
}