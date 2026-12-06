package cn.tolim.brainid.communal.data.authorization;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class OrgDomainServiceTest {

    private final OrgDomainRepository repository = mock(OrgDomainRepository.class);
    private final OrgDomainService service = new OrgDomainService(repository);

    @Test
    void resolvesOrganizationIdFromEmailDomainCaseInsensitively() {
        when(repository.findByDomain("inst-1", "example.com"))
                .thenReturn(new OrgDomain("domain-1", "inst-1", "org-1", "example.com",
                        "admin-1", null));

        assertThat(service.resolveOrgIdByEmailDomain("inst-1", "Alice@Example.COM"))
                .contains("org-1");
    }

    @Test
    void returnsEmptyWhenTheDomainIsNotMapped() {
        when(repository.findByDomain("inst-1", "unknown.test")).thenReturn(null);

        assertThat(service.resolveOrgIdByEmailDomain("inst-1", "alice@unknown.test")).isEmpty();
    }

    @Test
    void returnsEmptyForAddressesWithoutADomain() {
        assertThat(service.resolveOrgIdByEmailDomain("inst-1", "alice")).isEmpty();
        assertThat(service.resolveOrgIdByEmailDomain("inst-1", "alice@")).isEmpty();
        assertThat(service.resolveOrgIdByEmailDomain("inst-1", null)).isEmpty();
    }

    @Test
    void resolvesRegisteredDomainsForLoginRouting() {
        OrgDomain registered = new OrgDomain("domain-1", "inst-1", "org-1", "example.com",
                "admin-1", null);
        OrgDomain second = new OrgDomain("domain-2", "inst-1", "org-2", "second.test",
                "admin-1", null);
        when(repository.findByDomain("inst-1", "example.com")).thenReturn(registered);
        when(repository.findByDomain("inst-1", "second.test")).thenReturn(second);

        assertThat(service.resolveDomain("inst-1", "alice@example.com")).contains(registered);
        assertThat(service.resolveDomain("inst-1", "alice@second.test")).contains(second);
        assertThat(service.resolveDomain("unknown-inst", "alice@example.com")).isEmpty();
    }

    @Test
    void findsDomainsByOrganization() {
        OrgDomain domain = new OrgDomain("domain-1", "inst-1", "org-1", "example.com",
                "admin-1", null);
        when(repository.findByOrg("inst-1", "org-1")).thenReturn(List.of(domain));

        assertThat(service.findByOrg("inst-1", "org-1")).containsExactly(domain);
    }
}