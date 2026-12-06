package cn.tolim.brainid.sso.interactive;

import cn.tolim.brainid.communal.data.authorization.OrgDomain;
import cn.tolim.brainid.communal.data.authorization.OrgDomainRepository;
import cn.tolim.brainid.communal.data.authorization.OrgDomainService;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class OrgDomainRoutingTest {

    private static final String INSTANCE = "inst-1";

    private final FakeOrgDomainRepository repository = new FakeOrgDomainRepository();
    private final OrgDomainService service = new OrgDomainService(repository);

    @Test
    void resolvesTheOrganizationThatOwnsTheVerifiedEmailDomain() {
        repository.add(INSTANCE, "org-1", "example.test", true);

        String resolvedOrgId = service.resolveVerifiedDomain(INSTANCE, "alice@example.test")
                .map(OrgDomain::orgId)
                .orElse(null);
        OrgDomainRouting.Route route = OrgDomainRouting.route(null, resolvedOrgId, false);

        assertThat(route.orgId()).isEqualTo("org-1");
        assertThat(route.rejected()).isFalse();
    }

    @Test
    void anUnmappedDomainKeepsTheAccountOrganization() {
        String resolvedOrgId = service.resolveVerifiedDomain(INSTANCE, "alice@unknown.test")
                .map(OrgDomain::orgId)
                .orElse(null);
        OrgDomainRouting.Route route = OrgDomainRouting.route("org-2", resolvedOrgId, true);

        assertThat(route.orgId()).isEqualTo("org-2");
        assertThat(route.rejected()).isFalse();
    }

    @Test
    void anUnverifiedDomainIsIgnoredForLoginRouting() {
        repository.add(INSTANCE, "org-1", "pending.test", false);

        assertThat(service.resolveVerifiedDomain(INSTANCE, "alice@pending.test")).isEmpty();
    }

    @Test
    void aMatchingAccountOrganizationIsAcceptedEvenWhenEnforced() {
        OrgDomainRouting.Route route = OrgDomainRouting.route("org-1", "org-1", true);

        assertThat(route.orgId()).isEqualTo("org-1");
        assertThat(route.rejected()).isFalse();
    }

    @Test
    void aMismatchedAccountOrganizationIsRejectedOnlyWhenEnforced() {
        OrgDomainRouting.Route enforced = OrgDomainRouting.route("org-2", "org-1", true);
        OrgDomainRouting.Route permissive = OrgDomainRouting.route("org-2", "org-1", false);

        assertThat(enforced.rejected()).isTrue();
        assertThat(enforced.orgId()).isEqualTo("org-2");
        assertThat(permissive.rejected()).isFalse();
        assertThat(permissive.orgId()).isEqualTo("org-2");
    }

    private static final class FakeOrgDomainRepository implements OrgDomainRepository {

        private final Map<String, OrgDomain> domains = new HashMap<>();

        private void add(String instId, String orgId, String domain, boolean verified) {
            OrgDomain mapping = new OrgDomain("domain-" + domain, instId, orgId, domain,
                    verified, "admin-1", null);
            domains.put(instId + "|" + domain, mapping);
        }

        @Override
        public List<OrgDomain> list(String instId, String orgId, int limit, int offset) {
            throw new UnsupportedOperationException("listing is not part of login routing");
        }

        @Override
        public long count(String instId, String orgId) {
            throw new UnsupportedOperationException("counting is not part of login routing");
        }

        @Override
        public OrgDomain findById(String instId, String id) {
            throw new UnsupportedOperationException("id lookup is not part of login routing");
        }

        @Override
        public OrgDomain findByDomain(String instId, String domain) {
            return domains.get(instId + "|" + domain);
        }

        @Override
        public List<OrgDomain> findByOrg(String instId, String orgId) {
            throw new UnsupportedOperationException("org lookup is not part of login routing");
        }

        @Override
        public OrgDomain insert(String instId, String orgId, String domain, String createdBy) {
            throw new UnsupportedOperationException("inserting is not part of login routing");
        }

        @Override
        public OrgDomain updateVerified(String instId, String id, boolean verified) {
            throw new UnsupportedOperationException("updating is not part of login routing");
        }

        @Override
        public boolean delete(String instId, String id) {
            throw new UnsupportedOperationException("deleting is not part of login routing");
        }
    }
}