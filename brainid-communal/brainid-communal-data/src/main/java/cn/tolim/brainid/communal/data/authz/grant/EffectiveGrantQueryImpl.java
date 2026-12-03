package cn.tolim.brainid.communal.data.authz.grant;

import cn.tolim.brainid.communal.data.authz.decision.EffectiveGrant;
import cn.tolim.brainid.communal.data.authz.decision.EffectiveGrantQuery;
import cn.tolim.brainid.communal.data.authz.decision.GrantSource;
import cn.tolim.brainid.communal.data.authz.decision.SourceType;
import org.springframework.stereotype.Repository;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Repository
public class EffectiveGrantQueryImpl implements EffectiveGrantQuery {

    private static final Comparator<EffectiveGrant> GRANT_ORDER =
            Comparator.comparing((EffectiveGrant grant) -> grant.source().type())
                    .thenComparing(grant -> grant.source().id())
                    .thenComparing(grant -> grant.source().code())
                    .thenComparing(grant -> grant.source().name(),
                            Comparator.nullsFirst(String::compareTo))
                    .thenComparing(EffectiveGrant::code)
                    .thenComparing(EffectiveGrant::resourceName)
                    .thenComparing(EffectiveGrant::resourceType);

    private final EffectiveGrantMapper mapper;

    public EffectiveGrantQueryImpl(EffectiveGrantMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public List<EffectiveGrant> findEffectiveGrants(String instId, String appId, String userId) {
        requireText("instId", instId);
        requireText("appId", appId);
        requireText("userId", userId);

        List<EffectiveGrant> sortedGrants = mapper.findEffectiveGrants(instId, appId, userId)
                .stream()
                .map(this::toGrant)
                .sorted(GRANT_ORDER)
                .toList();
        Map<GrantKey, EffectiveGrant> uniqueGrants = new LinkedHashMap<>();
        for (EffectiveGrant grant : sortedGrants) {
            GrantKey key = new GrantKey(grant.source().type(), grant.source().id(), grant.code());
            uniqueGrants.putIfAbsent(key, grant);
        }
        return List.copyOf(uniqueGrants.values());
    }

    private EffectiveGrant toGrant(EffectiveGrantRow row) {
        GrantSource source = new GrantSource(
                SourceType.valueOf(row.getSourceType()),
                row.getSourceId(),
                row.getSourceCode(),
                row.getSourceName());
        return new EffectiveGrant(
                row.getResourceCode(),
                row.getResourceName(),
                row.getResourceType(),
                source);
    }

    private static void requireText(String parameter, String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(
                    parameter + " must not be null or blank: '" + value + "'");
        }
    }

    private record GrantKey(SourceType sourceType, String sourceId, String code) {
    }
}
