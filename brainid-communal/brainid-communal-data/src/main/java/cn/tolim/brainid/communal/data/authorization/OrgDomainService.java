package cn.tolim.brainid.communal.data.authorization;

import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

@Service
public class OrgDomainService {

    private final OrgDomainRepository orgDomainRepository;

    public OrgDomainService(OrgDomainRepository orgDomainRepository) {
        this.orgDomainRepository = orgDomainRepository;
    }

    public Optional<String> resolveOrgIdByEmailDomain(String instId, String email) {
        return resolveDomain(instId, email).map(OrgDomain::orgId);
    }

    public Optional<OrgDomain> resolveVerifiedDomain(String instId, String email) {
        return resolveDomain(instId, email).filter(OrgDomain::verified);
    }

    public List<OrgDomain> findByOrg(String instId, String orgId) {
        return orgDomainRepository.findByOrg(instId, orgId);
    }

    private Optional<OrgDomain> resolveDomain(String instId, String email) {
        String domain = emailDomain(email);
        if (domain == null || instId == null || instId.isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(orgDomainRepository.findByDomain(instId, domain));
    }

    private static String emailDomain(String email) {
        if (email == null) {
            return null;
        }
        int separator = email.lastIndexOf('@');
        if (separator < 0 || separator == email.length() - 1) {
            return null;
        }
        return email.substring(separator + 1).trim().toLowerCase(Locale.ROOT);
    }
}