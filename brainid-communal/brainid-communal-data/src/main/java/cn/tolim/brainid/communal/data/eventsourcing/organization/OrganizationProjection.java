package cn.tolim.brainid.communal.data.eventsourcing.organization;

import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.data.eventsourcing.DomainEvent;
import cn.tolim.brainid.communal.data.eventsourcing.EventJson;
import cn.tolim.brainid.communal.data.eventsourcing.Projection;
import cn.tolim.brainid.communal.data.idm.entity.Organizations;
import cn.tolim.brainid.communal.data.organization.service.OrganizationsService;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
public class OrganizationProjection implements Projection {

    private final OrganizationsService organizationsService;

    public OrganizationProjection(OrganizationsService organizationsService) {
        this.organizationsService = organizationsService;
    }

    @Override
    public String name() {
        return OrganizationEvents.PROJECTION_NAME;
    }

    @Override
    public boolean supports(String aggregateType) {
        return OrganizationEvents.AGGREGATE_TYPE.equals(aggregateType);
    }

    @Override
    public void apply(DomainEvent event) {
        switch (event.eventType()) {
            case OrganizationEvents.ORGANIZATION_CREATED, OrganizationEvents.ORGANIZATION_UPDATED,
                 OrganizationEvents.ORGANIZATION_ORG_PATH_CHANGED,
                 OrganizationEvents.ORGANIZATION_IMPORTED -> upsert(event);
            case OrganizationEvents.ORGANIZATION_DELETED -> organizationsService.delete(
                    event.aggregateId(), event.instId());
            default -> throw new IllegalStateException(
                    "Unsupported organization event type " + event.eventType());
        }
    }

    private void upsert(DomainEvent event) {
        Map<String, Object> payload = EventJson.readObject(event.payloadJson());
        Organizations organization = OrganizationEventPayloads.toEntity(payload);
        if (organizationsService.update(organization, event.instId())) {
            return;
        }
        try {
            if (!organizationsService.insert(organization)) {
                throw new IllegalStateException(
                        "Organization read model row could not be written: " + event.aggregateId());
            }
        } catch (DuplicateKeyException exception) {
            throw new ConflictException("ORGANIZATION_CONFLICT",
                    "Organization " + event.aggregateId() + " collides with an existing row in "
                            + event.instId(), exception);
        }
    }
}