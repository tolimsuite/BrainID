package cn.tolim.brainid.communal.data.eventsourcing.organization;

import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.data.eventsourcing.DomainEvent;
import cn.tolim.brainid.communal.data.eventsourcing.EventJson;
import cn.tolim.brainid.communal.data.idm.entity.Organizations;
import cn.tolim.brainid.communal.data.organization.service.OrganizationsService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DuplicateKeyException;

import java.time.Instant;
import java.util.Date;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class OrganizationProjectionTest {

    private static final Instant OCCURRED_AT = Instant.parse("2026-02-01T10:00:00Z");

    private final OrganizationsService organizationsService = mock(OrganizationsService.class);
    private final OrganizationProjection projection =
            new OrganizationProjection(organizationsService);

    @Test
    void createdEventInsertsTheRowWhenTheReadModelHasNoCopy() {
        when(organizationsService.update(any(Organizations.class), eq("inst-1")))
                .thenReturn(false);
        when(organizationsService.insert(any(Organizations.class))).thenReturn(true);

        projection.apply(event(1L, OrganizationEvents.ORGANIZATION_CREATED));

        ArgumentCaptor<Organizations> inserted = ArgumentCaptor.forClass(Organizations.class);
        verify(organizationsService).insert(inserted.capture());
        Organizations organization = inserted.getValue();
        assertThat(organization.getId()).isEqualTo("org-1");
        assertThat(organization.getInstId()).isEqualTo("inst-1");
        assertThat(organization.getOrgCode()).isEqualTo("CODE-1");
        assertThat(organization.getOrgName()).isEqualTo("Org 1");
        assertThat(organization.getFullName()).isEqualTo("Organization One");
        assertThat(organization.getParentId()).isEqualTo("parent-1");
        assertThat(organization.getCodePath()).isEqualTo("/parent-1/org-1/");
        assertThat(organization.getNamePath()).isEqualTo("/Parent/Org 1/");
        assertThat(organization.getLevel()).isEqualTo(2);
        assertThat(organization.getSortIndex()).isEqualTo(5L);
        assertThat(organization.getStatus()).isEqualTo(1);
        assertThat(organization.getDescription()).isEqualTo("Description");
        assertThat(organization.getCreatedDate())
                .isEqualTo(Date.from(Instant.parse("2026-01-01T08:00:00Z")));
    }

    @Test
    void updatedEventUpsertsTheRow() {
        when(organizationsService.update(any(Organizations.class), eq("inst-1")))
                .thenReturn(true);

        projection.apply(event(2L, OrganizationEvents.ORGANIZATION_UPDATED));

        verify(organizationsService).update(any(Organizations.class), eq("inst-1"));
        verify(organizationsService, never()).insert(any(Organizations.class));
    }

    @Test
    void orgPathChangedEventUpsertsThePaths() {
        when(organizationsService.update(any(Organizations.class), eq("inst-1")))
                .thenReturn(true);

        projection.apply(event(3L, OrganizationEvents.ORGANIZATION_ORG_PATH_CHANGED));

        ArgumentCaptor<Organizations> updated = ArgumentCaptor.forClass(Organizations.class);
        verify(organizationsService).update(updated.capture(), eq("inst-1"));
        assertThat(updated.getValue().getCodePath()).isEqualTo("/parent-1/org-1/");
        assertThat(updated.getValue().getNamePath()).isEqualTo("/Parent/Org 1/");
    }

    @Test
    void importedEventFailsWhenTheUpsertCannotWriteTheRow() {
        when(organizationsService.update(any(Organizations.class), eq("inst-1")))
                .thenReturn(false);
        when(organizationsService.insert(any(Organizations.class))).thenReturn(false);

        assertThatThrownBy(() ->
                projection.apply(event(4L, OrganizationEvents.ORGANIZATION_IMPORTED)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("org-1");
    }

    @Test
    void duplicateOrganizationRowIsReportedAsAConflict() {
        when(organizationsService.update(any(Organizations.class), eq("inst-1")))
                .thenReturn(false);
        when(organizationsService.insert(any(Organizations.class)))
                .thenThrow(new DuplicateKeyException("pk_brainid_organizations"));

        assertThatThrownBy(() ->
                projection.apply(event(4L, OrganizationEvents.ORGANIZATION_CREATED)))
                .isInstanceOfSatisfying(ConflictException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("ORGANIZATION_CONFLICT"));
    }

    @Test
    void deletedEventRemovesTheRow() {
        projection.apply(event(5L, OrganizationEvents.ORGANIZATION_DELETED));

        verify(organizationsService).delete("org-1", "inst-1");
    }

    @Test
    void unknownEventTypeFailsLoudly() {
        assertThatThrownBy(() -> projection.apply(event(6L, "ORGANIZATION_MERGED")))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("ORGANIZATION_MERGED");
    }

    @Test
    void projectionIsNamespacedToTheOrganizationAggregate() {
        assertThat(projection.name()).isEqualTo("organization-read-model");
        assertThat(projection.supports("organization")).isTrue();
        assertThat(projection.supports("user")).isFalse();
    }

    private static DomainEvent event(long seq, String eventType) {
        Organizations organization = new Organizations();
        organization.setId("org-1");
        organization.setInstId("inst-1");
        organization.setOrgCode("CODE-1");
        organization.setOrgName("Org 1");
        organization.setFullName("Organization One");
        organization.setParentId("parent-1");
        organization.setCodePath("/parent-1/org-1/");
        organization.setNamePath("/Parent/Org 1/");
        organization.setLevel(2);
        organization.setSortIndex(5L);
        organization.setStatus(1);
        organization.setDescription("Description");
        organization.setCreatedDate(Date.from(Instant.parse("2026-01-01T08:00:00Z")));
        Map<String, Object> payload = OrganizationEventPayloads.fullState(organization);
        return new DomainEvent("event-" + seq, seq, "inst-1", "organization", "org-1", seq,
                eventType, EventJson.write(payload), null, "admin-1", "admin", OCCURRED_AT);
    }
}