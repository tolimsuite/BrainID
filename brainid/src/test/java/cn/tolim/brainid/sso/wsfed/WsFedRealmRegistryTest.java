package cn.tolim.brainid.sso.wsfed;

import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.apps.entity.Apps;
import cn.tolim.brainid.communal.data.apps.entity.AppsSAML20Details;
import cn.tolim.brainid.communal.data.apps.service.AppsSaml20DetailsService;
import cn.tolim.brainid.communal.data.apps.service.AppsService;
import cn.tolim.brainid.communal.data.jpa.query.Condition;
import cn.tolim.brainid.communal.data.jpa.query.Operator;
import cn.tolim.brainid.communal.data.jpa.query.Query;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class WsFedRealmRegistryTest {

    private static final String REALM = "https://rp.example";

    private final AppsSaml20DetailsService saml20DetailsService =
            mock(AppsSaml20DetailsService.class);

    private final AppsService appsService = mock(AppsService.class);

    private final WsFedRealmRegistry registry =
            new WsFedRealmRegistry(saml20DetailsService, appsService);

    @Test
    void acceptsRealmMatchingSamlApplicationEntityId() {
        when(saml20DetailsService.query(any(Query.class)))
                .thenReturn(List.of(new AppsSAML20Details()));

        registry.verifyRegistered(REALM);

        ArgumentCaptor<Query> query = ArgumentCaptor.forClass(Query.class);
        verify(saml20DetailsService).query(query.capture());
        assertThat(query.getValue().getConditions()).containsExactly(
                new Condition(Operator.EQ, "entityId", REALM, List.of()));
        verifyNoInteractions(appsService);
    }

    @Test
    void acceptsRealmMatchingApplicationLoginUrl() {
        when(saml20DetailsService.query(any(Query.class))).thenReturn(List.of());
        when(appsService.query(any(Query.class))).thenReturn(List.of(new Apps()));

        registry.verifyRegistered(REALM);

        ArgumentCaptor<Query> query = ArgumentCaptor.forClass(Query.class);
        verify(appsService).query(query.capture());
        assertThat(query.getValue().getConditions()).containsExactly(
                new Condition(Operator.EQ, "loginUrl", REALM, List.of()));
    }

    @Test
    void rejectsUnknownRealm() {
        when(saml20DetailsService.query(any(Query.class))).thenReturn(List.of());
        when(appsService.query(any(Query.class))).thenReturn(List.of());

        assertThatThrownBy(() -> registry.verifyRegistered(REALM))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("not a registered application")
                .hasFieldOrPropertyWithValue("code", "WSFED_REALM_UNKNOWN");
    }

    @Test
    void rejectsRealmMatchingMultipleApplications() {
        when(saml20DetailsService.query(any(Query.class)))
                .thenReturn(List.of(new AppsSAML20Details(), new AppsSAML20Details()));

        assertThatThrownBy(() -> registry.verifyRegistered(REALM))
                .isInstanceOf(ValidationException.class)
                .hasFieldOrPropertyWithValue("code", "WSFED_REALM_AMBIGUOUS");
    }
}