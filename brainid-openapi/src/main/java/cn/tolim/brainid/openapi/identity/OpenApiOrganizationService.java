package cn.tolim.brainid.openapi.identity;

import cn.tolim.brainid.communal.core.constant.auth.ConstsStatus;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.common.entity.WebContext;
import cn.tolim.brainid.communal.data.eventsourcing.ActorResolver;
import cn.tolim.brainid.communal.data.eventsourcing.organization.OrganizationCommandService;
import cn.tolim.brainid.communal.data.idm.entity.Organizations;
import cn.tolim.brainid.communal.data.jpa.query.Query;
import cn.tolim.brainid.communal.data.organization.service.OrganizationsService;
import org.apache.commons.lang3.StringUtils;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;

@Service
public class OpenApiOrganizationService {

    private static final String SELECT_COLUMNS =
            "id, orgcode, orgname, parentid, codepath, namepath, level, status, createddate";
    private static final String PATH_SEPARATOR = "/";

    private final OrganizationsService organizationsService;
    private final JdbcTemplate jdbcTemplate;
    private final OrganizationCommandService organizationCommandService;
    private final ActorResolver actorResolver;

    public OpenApiOrganizationService(OrganizationsService organizationsService,
                                      JdbcTemplate jdbcTemplate,
                                      OrganizationCommandService organizationCommandService,
                                      ActorResolver actorResolver) {
        this.organizationsService = organizationsService;
        this.jdbcTemplate = jdbcTemplate;
        this.organizationCommandService = organizationCommandService;
        this.actorResolver = actorResolver;
    }

    @Transactional(readOnly = true)
    public OpenApiPage<OrganizationView> list(String instId, String name, String parentId,
                                              int page, int size) {
        int pageNumber = OpenApiPage.pageNumber(page);
        int pageSize = OpenApiPage.pageSize(size);
        StringBuilder sql = new StringBuilder(
                "select " + SELECT_COLUMNS + " from brainid_organizations where instid = ?");
        List<Object> arguments = new ArrayList<>();
        arguments.add(instId);
        if (StringUtils.isNotBlank(name)) {
            sql.append(" and orgname like concat('%', ?, '%')");
            arguments.add(name.trim());
        }
        if (StringUtils.isNotBlank(parentId)) {
            sql.append(" and parentid = ?");
            arguments.add(parentId.trim());
        }
        Long total = jdbcTemplate.queryForObject("select count(*) from (" + sql + ") matched",
                Long.class, arguments.toArray());
        sql.append(" order by sortindex, id limit ? offset ?");
        List<Object> pageArguments = new ArrayList<>(arguments);
        pageArguments.add(pageSize);
        pageArguments.add(OpenApiPage.offset(pageNumber, pageSize));
        List<OrganizationView> items = jdbcTemplate.query(sql.toString(),
                OpenApiOrganizationService::mapRow, pageArguments.toArray());
        return OpenApiPage.of(items, pageNumber, pageSize, total == null ? 0L : total);
    }

    @Transactional(readOnly = true)
    public OrganizationView get(String instId, String id) {
        return view(requireOrganization(instId, id));
    }

    @Transactional
    public OrganizationView create(String instId, OrganizationCreateRequest request) {
        Organizations organization = new Organizations();
        organization.setId(WebContext.genId());
        organization.setInstId(instId);
        organization.setOrgName(request.name().trim());
        organization.setOrgCode(StringUtils.isBlank(request.code())
                ? organization.getId() : request.code().trim());
        organization.setStatus(ConstsStatus.ACTIVE);
        organization.setCreatedDate(new Date());
        Organizations parent = attachParent(organization, instId, request.parentId(), null);
        fillHierarchy(organization, parent);
        organizationCommandService.create(instId, organization, actorResolver.resolve());
        return get(instId, organization.getId());
    }

    @Transactional
    public OrganizationView update(String instId, String id, OrganizationUpdateRequest request) {
        Organizations existing = requireOrganization(instId, id);
        Organizations change = new Organizations();
        change.setId(id);
        change.setInstId(instId);
        change.setOrgName(request.name() == null ? existing.getOrgName() : request.name().trim());
        change.setOrgCode(request.code() == null ? existing.getOrgCode() : request.code().trim());
        Organizations parent = request.parentId() == null
                ? storedParent(instId, existing)
                : attachParent(change, instId, request.parentId(), id);
        requireNoCycle(existing, parent);
        fillHierarchy(change, parent);
        change.setModifiedDate(new Date());
        organizationCommandService.update(instId, existing, change, actorResolver.resolve());
        return get(instId, id);
    }

    @Transactional
    public void delete(String instId, String id) {
        requireOrganization(instId, id);
        List<Organizations> children = organizationsService.query(
                Query.builder().eq("instid", instId).eq("parentid", id));
        if (!children.isEmpty()) {
            throw new ValidationException("ORGANIZATION_HAS_CHILDREN",
                    "Organization still has child organizations: " + id);
        }
        organizationCommandService.delete(instId, List.of(id), actorResolver.resolve());
    }

    private Organizations requireOrganization(String instId, String id) {
        Organizations organization = organizationsService.get(id, instId);
        if (organization == null) {
            throw new NotFoundException("ORGANIZATION_NOT_FOUND",
                    "Organization was not found: " + id);
        }
        return organization;
    }

    private Organizations storedParent(String instId, Organizations organization) {
        if (organization.getParentId() == null) {
            return organizationsService.get(Organizations.ROOT_ORG_ID, instId);
        }
        return organizationsService.get(organization.getParentId(), instId);
    }

    private Organizations attachParent(Organizations organization, String instId,
                                       String requestedParentId, String selfId) {
        if (requestedParentId != null && requestedParentId.isBlank()) {
            organization.setParentId(Organizations.ROOT_ORG_ID);
            return organizationsService.get(Organizations.ROOT_ORG_ID, instId);
        }
        String parentId = requestedParentId == null
                ? Organizations.ROOT_ORG_ID : requestedParentId.trim();
        if (parentId.equals(selfId)) {
            throw new ValidationException("ORGANIZATION_PARENT_SELF",
                    "An organization cannot be its own parent: " + parentId);
        }
        Organizations parent = organizationsService.get(parentId, instId);
        if (parent == null) {
            throw new NotFoundException("ORGANIZATION_PARENT_NOT_FOUND",
                    "Parent organization was not found: " + parentId);
        }
        organization.setParentId(parent.getId());
        organization.setParentCode(parent.getOrgCode());
        organization.setParentName(parent.getOrgName());
        return parent;
    }

    private void requireNoCycle(Organizations organization, Organizations parent) {
        String codePath = organization.getCodePath();
        if (parent == null || StringUtils.isBlank(codePath)
                || StringUtils.isBlank(parent.getCodePath())) {
            return;
        }
        String prefix = codePath + PATH_SEPARATOR;
        if (parent.getCodePath().equals(codePath) || parent.getCodePath().startsWith(prefix)) {
            throw new ValidationException("ORGANIZATION_PARENT_CYCLE",
                    "An organization cannot be moved under itself or its descendants: "
                            + parent.getId());
        }
    }

    private void fillHierarchy(Organizations organization, Organizations parent) {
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

    private static OrganizationView view(Organizations organization) {
        return new OrganizationView(
                organization.getId(),
                organization.getOrgCode(),
                organization.getOrgName(),
                organization.getParentId(),
                organization.getCodePath(),
                organization.getNamePath(),
                organization.getLevel(),
                organization.getStatus() == ConstsStatus.ACTIVE,
                organization.getStatus(),
                organization.getCreatedDate());
    }

    private static OrganizationView mapRow(java.sql.ResultSet resultSet, int rowNumber)
            throws java.sql.SQLException {
        int status = resultSet.getInt("status");
        return new OrganizationView(
                resultSet.getString("id"),
                resultSet.getString("orgcode"),
                resultSet.getString("orgname"),
                resultSet.getString("parentid"),
                resultSet.getString("codepath"),
                resultSet.getString("namepath"),
                resultSet.getInt("level"),
                status == ConstsStatus.ACTIVE,
                status,
                resultSet.getTimestamp("createddate"));
    }
}