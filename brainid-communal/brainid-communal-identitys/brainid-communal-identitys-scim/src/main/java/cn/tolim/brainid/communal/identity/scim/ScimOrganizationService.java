package cn.tolim.brainid.communal.identity.scim;

import cn.tolim.brainid.communal.core.constant.auth.ConstsStatus;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.idm.entity.Organizations;
import cn.tolim.brainid.communal.data.jpa.entity.JpaPageResults;
import cn.tolim.brainid.communal.data.organization.service.OrganizationsService;
import cn.tolim.brainid.communal.identity.scim.patch.ScimPatch;
import cn.tolim.brainid.communal.identity.scim.patch.ScimPatchApplier;
import cn.tolim.brainid.communal.identity.scim.resources.ScimMeta;
import cn.tolim.brainid.communal.identity.scim.resources.ScimOrganization;
import cn.tolim.brainid.communal.identity.scim.resources.ScimParameters;
import cn.tolim.brainid.communal.identity.scim.resources.ScimSearchResult;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Objects;
import java.util.Set;

@Service
public class ScimOrganizationService {

    private static final String PATH_SEPARATOR = "/";
    private static final Set<String> ROOT_PARENT_MARKERS = Set.of("0", "-1");

    private final OrganizationsService organizationsService;

    public ScimOrganizationService(OrganizationsService organizationsService) {
        this.organizationsService = organizationsService;
    }

    @Transactional(readOnly = true)
    public ScimOrganization get(String instId, String id) {
        return toScimOrganization(requireOrganization(instId, id));
    }

    @Transactional(readOnly = true)
    public ScimSearchResult<ScimOrganization> search(String instId, ScimParameters parameters) {
        parameters.parse();
        Organizations queryModel = new Organizations();
        queryModel.setInstId(instId);
        queryModel.setPageSize(parameters.getCount());
        queryModel.calculate(parameters.getStartIndex());
        JpaPageResults<Organizations> results = organizationsService.fetchPageResults(queryModel);
        List<ScimOrganization> rows = new ArrayList<>();
        for (Organizations organization : results.getRows()) {
            rows.add(toScimOrganization(organization));
        }
        return new ScimSearchResult<>(rows, results.getRecords(),
                queryModel.getPageSize(), parameters.getStartIndex());
    }

    @Transactional
    public ScimOrganization create(String instId, ScimOrganization scimOrganization) {
        Organizations organization = toOrganization(scimOrganization);
        organization.setInstId(instId);
        if (!organizationsService.insert(organization)) {
            throw new ValidationException("SCIM_ORGANIZATION_CREATE_FAILED",
                    "Organization could not be created");
        }
        return get(instId, organization.getId());
    }

    @Transactional
    public ScimOrganization replace(String instId, String id, ScimOrganization scimOrganization) {
        Organizations existing = requireOrganization(instId, id);
        Organizations update = toOrganization(scimOrganization);
        update.setId(id);
        update.setInstId(instId);
        update.setStatus(status(scimOrganization, existing.getStatus()));
        return applyHierarchy(instId, existing, update);
    }

    @Transactional
    public ScimOrganization patch(String instId, String id, ScimPatch patch) {
        Organizations existing = requireOrganization(instId, id);
        ScimOrganization patched = ScimPatchApplier.apply(toScimOrganization(existing), patch);
        Organizations update = toOrganization(patched);
        update.setId(id);
        update.setInstId(instId);
        update.setStatus(status(patched, existing.getStatus()));
        return applyHierarchy(instId, existing, update);
    }

    @Transactional
    public void delete(String instId, String id) {
        requireOrganization(instId, id);
        if (!organizationsService.delete(id, instId)) {
            throw new ValidationException("SCIM_ORGANIZATION_DELETE_FAILED",
                    "Organization could not be deleted: " + id);
        }
    }

    private ScimOrganization applyHierarchy(String instId, Organizations existing,
                                            Organizations update) {
        if (StringUtils.isBlank(update.getOrgName())) {
            throw new ValidationException("SCIM_ORGANIZATION_NAME_REQUIRED",
                    "An organization name is required");
        }
        requireSupportedStatus(update.getStatus());
        Organizations parent = resolveParent(instId, update.getParentId(), existing.getId());
        requireNoCycle(existing, parent);
        if (!Objects.equals(update.getParentId(), existing.getParentId())) {
            attachParent(update, parent);
        }
        fillHierarchy(update, parent);
        update.setModifiedDate(new Date());
        if (!organizationsService.update(update)) {
            throw new ValidationException("SCIM_ORGANIZATION_UPDATE_FAILED",
                    "Organization could not be updated: " + existing.getId());
        }
        return get(instId, existing.getId());
    }

    private Organizations requireOrganization(String instId, String id) {
        Organizations organization = organizationsService.get(id, instId);
        if (organization == null) {
            throw new NotFoundException("SCIM_ORGANIZATION_NOT_FOUND",
                    "Organization was not found: " + id);
        }
        return organization;
    }

    private Organizations resolveParent(String instId, String requestedParentId, String selfId) {
        if (isRootParent(requestedParentId)) {
            return organizationsService.get(Organizations.ROOT_ORG_ID, instId);
        }
        String parentId = requestedParentId.trim();
        if (parentId.equals(selfId)) {
            throw new ValidationException("SCIM_ORGANIZATION_PARENT_SELF",
                    "An organization cannot be its own parent: " + parentId);
        }
        Organizations parent = organizationsService.get(parentId, instId);
        if (parent == null) {
            throw new NotFoundException("SCIM_ORGANIZATION_PARENT_NOT_FOUND",
                    "Parent organization was not found: " + parentId);
        }
        return parent;
    }

    private static boolean isRootParent(String parentId) {
        return parentId == null || parentId.isBlank()
                || Organizations.ROOT_ORG_ID.equals(parentId.trim())
                || ROOT_PARENT_MARKERS.contains(parentId.trim());
    }

    private static void attachParent(Organizations organization, Organizations parent) {
        if (parent == null) {
            organization.setParentId(Organizations.ROOT_ORG_ID);
            organization.setParentCode("");
            organization.setParentName("");
            return;
        }
        organization.setParentId(parent.getId());
        organization.setParentCode(parent.getOrgCode());
        organization.setParentName(parent.getOrgName());
    }

    private static void requireNoCycle(Organizations existing, Organizations parent) {
        String codePath = existing.getCodePath();
        if (parent == null || StringUtils.isBlank(codePath)
                || StringUtils.isBlank(parent.getCodePath())) {
            return;
        }
        String prefix = codePath + PATH_SEPARATOR;
        if (parent.getCodePath().equals(codePath) || parent.getCodePath().startsWith(prefix)) {
            throw new ValidationException("SCIM_ORGANIZATION_PARENT_CYCLE",
                    "An organization cannot be moved under itself or its descendants: "
                            + parent.getId());
        }
    }

    private static void fillHierarchy(Organizations organization, Organizations parent) {
        String code = organization.getOrgCode();
        String name = organization.getOrgName();
        if (parent == null || StringUtils.isBlank(parent.getCodePath())) {
            organization.setCodePath(code);
            organization.setNamePath(name);
            organization.setLevel(1);
            return;
        }
        organization.setCodePath(parent.getCodePath() + PATH_SEPARATOR + code);
        organization.setNamePath(StringUtils.isBlank(parent.getNamePath())
                ? name : parent.getNamePath() + PATH_SEPARATOR + name);
        organization.setLevel(parent.getLevel() + 1);
    }

    private static int status(ScimOrganization scimOrganization, int fallback) {
        Integer status = scimOrganization.getStatus();
        if (status != null) {
            return status;
        }
        Boolean active = scimOrganization.getActive();
        if (active != null) {
            return active ? ConstsStatus.ACTIVE : ConstsStatus.INACTIVE;
        }
        return fallback;
    }

    private static void requireSupportedStatus(int status) {
        if (status != ConstsStatus.ACTIVE && status != ConstsStatus.INACTIVE) {
            throw new ValidationException("SCIM_ORGANIZATION_STATUS_INVALID",
                    "An organization status must be active or inactive: " + status);
        }
    }

    private static ScimOrganization toScimOrganization(Organizations organization) {
        ScimOrganization scimOrganization = new ScimOrganization();
        scimOrganization.setId(organization.getId());
        scimOrganization.setCode(organization.getOrgCode());
        scimOrganization.setName(organization.getOrgName());
        scimOrganization.setDisplayName(organization.getOrgName());
        scimOrganization.setFullName(organization.getFullName());
        scimOrganization.setType(organization.getType());
        scimOrganization.setLevel(organization.getLevel());
        scimOrganization.setDivision(organization.getDivision());
        scimOrganization.setSortOrder(organization.getSortOrder());
        scimOrganization.setCodePath(organization.getCodePath());
        scimOrganization.setNamePath(organization.getNamePath());
        scimOrganization.setDescription(organization.getDescription());
        scimOrganization.setParentId(organization.getParentId());
        scimOrganization.setParent(organization.getParentId());
        scimOrganization.setParentName(organization.getParentName());
        if (StringUtils.isNotBlank(organization.getSortOrder())) {
            scimOrganization.setOrder(Long.parseLong(organization.getSortOrder()));
        } else {
            scimOrganization.setOrder(1);
        }
        scimOrganization.setExternalId(organization.getId());
        scimOrganization.setStatus(organization.getStatus());
        scimOrganization.setActive(organization.getStatus() == ConstsStatus.ACTIVE);

        ScimMeta meta = new ScimMeta("Organization");
        if (organization.getCreatedDate() != null) {
            meta.setCreated(organization.getCreatedDate());
        }
        if (organization.getModifiedDate() != null) {
            meta.setLastModified(organization.getModifiedDate());
        }
        scimOrganization.setMeta(meta);
        return scimOrganization;
    }

    private static Organizations toOrganization(ScimOrganization scimOrganization) {
        Organizations organization = new Organizations();
        organization.setId(scimOrganization.getId());
        organization.setOrgCode(scimOrganization.getCode());
        organization.setFullName(scimOrganization.getFullName());
        organization.setOrgName(StringUtils.isNotBlank(scimOrganization.getName())
                ? scimOrganization.getName() : scimOrganization.getDisplayName());
        organization.setParentId(StringUtils.isNotBlank(scimOrganization.getParentId())
                ? scimOrganization.getParentId() : scimOrganization.getParent());
        organization.setParentCode(scimOrganization.getParentCode());
        organization.setParentName(scimOrganization.getParentName());
        organization.setSortOrder(StringUtils.isNotBlank(scimOrganization.getSortOrder())
                ? scimOrganization.getSortOrder() : scimOrganization.getOrder() + "");
        organization.setLevel(scimOrganization.getLevel());
        organization.setType(scimOrganization.getType());
        organization.setDivision(scimOrganization.getDivision());
        organization.setDescription(scimOrganization.getDescription());
        if (scimOrganization.getStatus() != null) {
            organization.setStatus(scimOrganization.getStatus());
        } else if (scimOrganization.getActive() != null) {
            organization.setStatus(scimOrganization.getActive()
                    ? ConstsStatus.ACTIVE : ConstsStatus.INACTIVE);
        }
        return organization;
    }
}