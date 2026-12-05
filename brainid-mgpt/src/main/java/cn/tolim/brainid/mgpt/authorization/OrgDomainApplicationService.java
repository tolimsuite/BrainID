package cn.tolim.brainid.mgpt.authorization;

import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.authorization.OrgDomain;
import cn.tolim.brainid.communal.data.authorization.OrgDomainRepository;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.organization.service.OrganizationsService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

@Service
public class OrgDomainApplicationService {

    private final OrgDomainRepository orgDomainRepository;
    private final OrganizationsService organizationsService;
    private final ConsoleScopeGuard scopeGuard;

    public OrgDomainApplicationService(OrgDomainRepository orgDomainRepository,
                                       OrganizationsService organizationsService,
                                       ConsoleScopeGuard scopeGuard) {
        this.orgDomainRepository = orgDomainRepository;
        this.organizationsService = organizationsService;
        this.scopeGuard = scopeGuard;
    }

    @Transactional(readOnly = true)
    public AuthorizationPage<OrgDomainViews.OrgDomainView> domains(String orgId, int page,
                                                                  int size,
                                                                  UserInfo currentUser) {
        String instId = currentUser.getInstId();
        if (!scopeGuard.isInstanceAdmin(currentUser)) {
            if (orgId == null || orgId.isBlank()) {
                throw new ValidationException("ORG_DOMAIN_ORG_REQUIRED",
                        "An organization is required to list its email domains");
            }
            scopeGuard.requireOrganizationScope(currentUser, orgId);
        }
        long total = orgDomainRepository.count(instId, orgId);
        List<OrgDomainViews.OrgDomainView> rows = orgDomainRepository
                .list(instId, orgId, AuthorizationPage.pageSize(size),
                        AuthorizationPage.offset(page, size))
                .stream()
                .map(OrgDomainApplicationService::view)
                .toList();
        return new AuthorizationPage<>(AuthorizationPage.pageNumber(page),
                AuthorizationPage.pageSize(size), total, rows);
    }

    @Transactional
    public OrgDomainViews.OrgDomainView create(OrgDomainViews.OrgDomainCreateRequest request,
                                               UserInfo currentUser) {
        String instId = currentUser.getInstId();
        if (organizationsService.get(request.orgId(), instId) == null) {
            throw new NotFoundException("ORGANIZATION_NOT_FOUND",
                    "Organization was not found: " + request.orgId());
        }
        scopeGuard.requireOrganizationScope(currentUser, request.orgId());
        String domain = request.domain().trim().toLowerCase(Locale.ROOT);
        return view(orgDomainRepository.insert(instId, request.orgId(), domain,
                currentUser.getId()));
    }

    @Transactional
    public OrgDomainViews.OrgDomainView update(String id, OrgDomainViews.OrgDomainUpdateRequest request,
                                              UserInfo currentUser) {
        requireDomain(id, currentUser);
        OrgDomain updated = orgDomainRepository.updateVerified(currentUser.getInstId(), id,
                request.verified());
        return view(updated);
    }

    @Transactional
    public void delete(String id, UserInfo currentUser) {
        requireDomain(id, currentUser);
        if (!orgDomainRepository.delete(currentUser.getInstId(), id)) {
            throw new NotFoundException("ORG_DOMAIN_NOT_FOUND",
                    "Organization domain was not found: " + id);
        }
    }

    private void requireDomain(String id, UserInfo currentUser) {
        OrgDomain domain = orgDomainRepository.findById(currentUser.getInstId(), id);
        if (domain == null) {
            throw new NotFoundException("ORG_DOMAIN_NOT_FOUND",
                    "Organization domain was not found: " + id);
        }
        scopeGuard.requireOrganizationScope(currentUser, domain.orgId());
    }

    private static OrgDomainViews.OrgDomainView view(OrgDomain domain) {
        return new OrgDomainViews.OrgDomainView(domain.id(), domain.orgId(), domain.domain(),
                domain.verified(), domain.createdBy(), domain.createdDate());
    }
}