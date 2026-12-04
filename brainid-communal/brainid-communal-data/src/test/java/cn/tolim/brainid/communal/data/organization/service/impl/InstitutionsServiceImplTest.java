package cn.tolim.brainid.communal.data.organization.service.impl;

import cn.tolim.brainid.communal.data.organization.entity.Institutions;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.spy;

class InstitutionsServiceImplTest {

    private static final String DOMAIN = "no-console.example.test";
    private static final String INST_ID = "inst-no-console";

    @AfterEach
    void clearCache() {
        InstitutionsServiceImpl.institutionsStore.invalidate(DOMAIN);
        InstitutionsServiceImpl.institutionsStore.invalidate(INST_ID);
    }

    @Test
    void nullConsoleDomainIsNotCachedAndLookupsStayConsistent() {
        Institutions institution = new Institutions();
        institution.setId(INST_ID);
        institution.setName("Institution without console domain");
        institution.setDomain(DOMAIN);
        institution.setConsoleDomain(null);
        InstitutionsServiceImpl service = spy(new InstitutionsServiceImpl());
        doReturn(institution).when(service).findByDomain(anyString());

        assertThat(service.get(DOMAIN)).isSameAs(institution);
        assertThat(service.get(INST_ID)).isSameAs(institution);
        assertThatCode(() -> service.clearInstitutionsCache(DOMAIN))
                .doesNotThrowAnyException();
        assertThat(service.get(DOMAIN)).isSameAs(institution);
    }
}
