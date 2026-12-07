package cn.tolim.brainid.mgpt.organization;

import cn.tolim.brainid.communal.data.eventsourcing.ActorResolver;
import cn.tolim.brainid.communal.data.eventsourcing.organization.OrganizationCommandService;
import cn.tolim.brainid.mgpt.authorization.ConsoleScopeGuard;
import cn.tolim.brainid.mgpt.support.AdminDtoMapper;
import cn.tolim.brainid.mgpt.support.PageResult;
import cn.tolim.brainid.mgpt.support.PageWindow;
import cn.tolim.brainid.communal.core.constant.auth.ConstsAct;
import cn.tolim.brainid.communal.core.constant.auth.ConstsActResult;
import cn.tolim.brainid.communal.core.constant.auth.ConstsEntryType;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.core.util.io.ExcelUtils;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.data.history.service.HistorySystemLogsService;
import cn.tolim.brainid.communal.data.idm.entity.Organizations;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.jpa.entity.JpaPageResults;
import cn.tolim.brainid.communal.data.jpa.query.Query;
import cn.tolim.brainid.communal.data.organization.service.OrganizationsService;
import org.apache.commons.lang3.StringUtils;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

@Service
public class OrganizationApplicationService {

    private static final int MAX_HIERARCHY_DEPTH = 64;
    private static final JsonMapper JSON_MAPPER = JsonMapper.builder().build();

    private static final Comparator<Organizations> ORGANIZATION_ORDER =
            Comparator.comparingLong(Organizations::getSortIndex)
                    .thenComparing(Organizations::getId);

    private final OrganizationsService organizationsService;
    private final HistorySystemLogsService systemLogs;
    private final AdminDtoMapper dtoMapper;
    private final ConsoleScopeGuard scopeGuard;
    private final OrganizationCommandService organizationCommandService;
    private final ActorResolver actorResolver;

    public OrganizationApplicationService(OrganizationsService organizationsService,
                                          HistorySystemLogsService systemLogs,
                                          AdminDtoMapper dtoMapper,
                                          ConsoleScopeGuard scopeGuard,
                                          OrganizationCommandService organizationCommandService,
                                          ActorResolver actorResolver) {
        this.organizationsService = organizationsService;
        this.systemLogs = systemLogs;
        this.dtoMapper = dtoMapper;
        this.scopeGuard = scopeGuard;
        this.organizationCommandService = organizationCommandService;
        this.actorResolver = actorResolver;
    }

    @Transactional(readOnly = true)
    public PageResult<OrganizationView> fetch(OrganizationQuery query, UserInfo currentUser) {
        if (!scopeGuard.isInstanceAdmin(currentUser)) {
            return fetchScoped(query, currentUser);
        }
        Organizations entity = toEntity(query, currentUser);
        JpaPageResults<Organizations> results = organizationsService.fetchPageResults(entity);
        return PageResult.from(results, this::view);
    }

    @Transactional(readOnly = true)
    public List<OrganizationView> query(OrganizationQuery query, UserInfo currentUser) {
        if (!scopeGuard.isInstanceAdmin(currentUser)) {
            return queryScoped(query, currentUser);
        }
        Organizations entity = toEntity(query, currentUser);
        List<Organizations> organizations = organizationsService.query(entity);
        if (organizations == null) {
            return null;
        }
        return organizations.stream().map(this::view).toList();
    }

    @Transactional(readOnly = true)
    public OrganizationView get(String id, UserInfo currentUser) {
        Organizations entity = requireOrganization(id, currentUser);
        return view(entity);
    }

    private Organizations requireOrganization(String id, UserInfo currentUser) {
        Organizations entity = organizationsService.get(id, currentUser.getInstId());
        if (entity == null) {
            throw new NotFoundException("ORGANIZATION_NOT_FOUND",
                    "Organization was not found: " + id);
        }
        scopeGuard.requireOrganizationScope(currentUser, entity.getId());
        return entity;
    }

    @Transactional
    public void create(OrganizationView request, UserInfo currentUser) {
        Organizations entity = entity(request);
        entity.setInstId(currentUser.getInstId());
        validatePolicies(entity);
        String parentId = entity.getParentId();
        if (isSelfParent(parentId, entity.getId(), currentUser.getInstId())) {
            throw new ValidationException("ORGANIZATION_PARENT_SELF",
                    "An organization cannot be its own parent");
        }
        if (!isRootMarker(parentId, entity.getId(), currentUser.getInstId())) {
            requireParent(parentId, currentUser);
        }
        organizationCommandService.create(currentUser.getInstId(), entity,
                actorResolver.resolve());

        systemLogs.insert(ConstsEntryType.ORGANIZATION, entity, ConstsAct.CREATE,
                ConstsActResult.SUCCESS, currentUser);
    }

    @Transactional
    public void update(OrganizationView request, UserInfo currentUser) {
        Organizations existing = requireOrganization(request.id(), currentUser);
        Organizations entity = entity(request);
        entity.setInstId(currentUser.getInstId());
        preservePolicies(entity, existing);
        validatePolicies(entity);
        String parentId = entity.getParentId();
        if (isSelfParent(parentId, existing.getId(), currentUser.getInstId())) {
            throw new ValidationException("ORGANIZATION_PARENT_SELF",
                    "An organization cannot be its own parent");
        }
        if (!isRootMarker(parentId, existing.getId(), currentUser.getInstId())) {
            Organizations parent = requireParent(parentId, currentUser);
            if (isSelfOrDescendant(parent, existing)) {
                throw new ValidationException("ORGANIZATION_PARENT_CYCLE",
                        "An organization cannot be moved under itself or its descendants");
            }
        }
        organizationCommandService.update(currentUser.getInstId(), existing, entity,
                actorResolver.resolve());

        systemLogs.insert(ConstsEntryType.ORGANIZATION, entity, ConstsAct.UPDATE,
                ConstsActResult.SUCCESS, currentUser);
    }

    @Transactional
    public void delete(List<String> ids, UserInfo currentUser) {
        for (String id : ids) {
            requireOrganization(id, currentUser);
        }
        if (ids.contains(Organizations.ROOT_ORG_ID)) {
            throw new ValidationException("ROOT_ORGANIZATION_DELETE",
                    "The root organization cannot be deleted");
        }
        Set<String> deleting = new HashSet<>(ids);
        List<Organizations> organizations = organizationsService.query(
                Query.builder().eq("instid", currentUser.getInstId()));
        if (organizations != null) {
            for (Organizations organization : organizations) {
                if (deleting.contains(organization.getParentId())
                        && !deleting.contains(organization.getId())) {
                    throw new ValidationException("ORGANIZATION_HAS_CHILDREN",
                            "Organization " + organization.getParentId()
                                    + " still has child organizations and cannot be deleted");
                }
            }
        }
        organizationCommandService.delete(currentUser.getInstId(), ids, actorResolver.resolve());

        systemLogs.insert(ConstsEntryType.ORGANIZATION, ids, ConstsAct.DELETE,
                ConstsActResult.SUCCESS, currentUser);
    }

    @Transactional(readOnly = true)
    public TreeAttributesView tree(UserInfo currentUser) {
        Query tenantQuery = Query.builder().eq("instid", currentUser.getInstId());
        List<Organizations> organizations = scopeGuard.isInstanceAdmin(currentUser)
                ? organizationsService.query(tenantQuery)
                : scopedOrganizations(currentUser);
        Set<String> tenantOrganizationIds = new HashSet<>();
        if (organizations != null) {
            organizations.forEach(organization -> tenantOrganizationIds.add(organization.getId()));
        }
        List<TreeNodeView> nodes = new ArrayList<>();
        TreeNodeView root = null;
        if (organizations != null) {
            for (Organizations organization : organizations) {
                TreeNodeView node = treeNode(organization, currentUser, tenantOrganizationIds);
                nodes.add(node);
                if (isRoot(organization, currentUser, tenantOrganizationIds)) {
                    root = node;
                }
            }
        }
        return new TreeAttributesView(root, nodes, nodes.size());
    }

    private PageResult<OrganizationView> fetchScoped(OrganizationQuery query,
                                                     UserInfo currentUser) {
        PageWindow window = PageWindow.of(query.pageNumber(), query.pageSize());
        Set<String> scopeIds = scopedOrganizationIds(query, currentUser);
        if (scopeIds.isEmpty()) {
            return new PageResult<>(window.page(), window.size(), 0, 0, List.of());
        }
        List<Organizations> organizations = organizationsService.query(
                scopedQuery(query, currentUser, scopeIds)).stream()
                .sorted(ORGANIZATION_ORDER)
                .toList();
        int start = Math.min(window.offset(), organizations.size());
        int end = Math.min(start + window.size(), organizations.size());
        List<OrganizationView> rows = organizations.subList(start, end).stream()
                .map(this::view)
                .toList();
        return new PageResult<>(window.page(), window.size(),
                window.totalPages(organizations.size()), organizations.size(), rows);
    }

    private List<OrganizationView> queryScoped(OrganizationQuery query, UserInfo currentUser) {
        Set<String> scopeIds = scopedOrganizationIds(query, currentUser);
        if (scopeIds.isEmpty()) {
            return List.of();
        }
        return organizationsService.query(scopedQuery(query, currentUser, scopeIds)).stream()
                .sorted(ORGANIZATION_ORDER)
                .map(this::view)
                .toList();
    }

    private List<Organizations> scopedOrganizations(UserInfo currentUser) {
        Set<String> scopeIds = scopeGuard.orgScopes(currentUser);
        if (scopeIds.isEmpty()) {
            return List.of();
        }
        return organizationsService.query(Query.builder()
                        .eq("instid", currentUser.getInstId())
                        .in("id", scopeIds.toArray())).stream()
                .sorted(ORGANIZATION_ORDER)
                .toList();
    }

    private Set<String> scopedOrganizationIds(OrganizationQuery query, UserInfo currentUser) {
        Set<String> scopeIds = scopeGuard.orgScopes(currentUser);
        if (StringUtils.isBlank(query.id())) {
            return scopeIds;
        }
        return scopeIds.contains(query.id()) ? Set.of(query.id()) : Set.of();
    }

    private Query scopedQuery(OrganizationQuery query, UserInfo currentUser,
                              Set<String> scopeIds) {
        Query scoped = Query.builder()
                .eq("instid", currentUser.getInstId())
                .in("id", scopeIds.toArray());
        if (StringUtils.isNotBlank(query.id())) {
            scoped.eq("id", query.id());
        }
        String orgName = StringUtils.isNotBlank(query.orgName())
                ? query.orgName() : query.name();
        if (StringUtils.isNotBlank(orgName)) {
            scoped.like("orgname", orgName);
        }
        if (StringUtils.isNotBlank(query.parentId())) {
            scoped.eq("parentid", query.parentId());
        }
        if (StringUtils.isNotBlank(query.parentName())) {
            scoped.like("parentname", query.parentName());
        }
        return scoped;
    }

    @Transactional
    public void importOrganizations(OrganizationImportForm form, UserInfo currentUser) {
        MultipartFile excelFile = form.excelFile();
        if (excelFile == null || excelFile.isEmpty()) {
            throw new ValidationException("EXCEL_FILE_REQUIRED",
                    "An Excel file is required");
        }
        validateExcelName(excelFile);
        List<Organizations> organizations = readOrganizations(excelFile, currentUser);
        if (organizations.isEmpty()) {
            throw new ValidationException("ORGANIZATION_IMPORT_EMPTY",
                    "The import workbook contains no organization rows");
        }
        List<Organizations> unique = organizations.stream()
                .collect(java.util.stream.Collectors.collectingAndThen(
                        java.util.stream.Collectors.toCollection(
                                () -> new TreeSet<>(Comparator.comparing(Organizations::getId))),
                        ArrayList::new));
        organizationCommandService.importOrganizations(currentUser.getInstId(), unique,
                actorResolver.resolve());
    }

    private static void preservePolicies(Organizations target, Organizations existing) {
        if (target.getBasicProfile() == null) {
            target.setBasicProfile(existing.getBasicProfile());
        }
        if (target.getPasswordPolicy() == null) {
            target.setPasswordPolicy(existing.getPasswordPolicy());
        }
        if (target.getAccountItems() == null) {
            target.setAccountItems(existing.getAccountItems());
        }
        if (target.getSecurityPolicy() == null) {
            target.setSecurityPolicy(existing.getSecurityPolicy());
        }
        if (target.getEnterprisePolicy() == null) {
            target.setEnterprisePolicy(existing.getEnterprisePolicy());
        }
        if (target.getAdvancedPolicy() == null) {
            target.setAdvancedPolicy(existing.getAdvancedPolicy());
        }
    }

    private static void validatePolicies(Organizations organization) {
        requireJsonObject("basicProfile", organization.getBasicProfile());
        requireJsonObject("passwordPolicy", organization.getPasswordPolicy());
        requireJsonArray("accountItems", organization.getAccountItems());
        requireJsonObject("securityPolicy", organization.getSecurityPolicy());
        requireJsonObject("enterprisePolicy", organization.getEnterprisePolicy());
        requireJsonObject("advancedPolicy", organization.getAdvancedPolicy());
    }

    private static void requireJsonObject(String field, String json) {
        requireJson(field, json, true);
    }

    private static void requireJsonArray(String field, String json) {
        requireJson(field, json, false);
    }

    private static void requireJson(String field, String json, boolean object) {
        if (StringUtils.isBlank(json)) {
            return;
        }
        JsonNode node;
        try {
            node = JSON_MAPPER.readTree(json);
        } catch (JacksonException exception) {
            throw new ValidationException("ORGANIZATION_POLICY_INVALID",
                    "Organization " + field + " must be valid JSON", exception);
        }
        if (object ? !node.isObject() : !node.isArray()) {
            throw new ValidationException("ORGANIZATION_POLICY_INVALID",
                    "Organization " + field + " must be a JSON "
                            + (object ? "object" : "array"));
        }
    }

    private Organizations toEntity(OrganizationQuery query, UserInfo currentUser) {
        Organizations entity = new Organizations();
        entity.setId(query.id());
        entity.setOrgName(query.orgName());
        entity.setParentId(query.parentId());
        entity.setParentName(query.parentName());
        if (query.name() != null && query.orgName() == null) {
            entity.setOrgName(query.name());
        }
        entity.setInstId(currentUser.getInstId());
        applyPage(entity, query.pageNumber(), query.pageSize(), query.sortKey(),
                query.sortOrder(), query.rows(), query.startRow());
        return entity;
    }

    private Organizations entity(OrganizationView view) {
        return dtoMapper.entity(view, Organizations.class);
    }

    private OrganizationView view(Organizations organization) {
        return dtoMapper.view(organization, OrganizationView.class);
    }

    private TreeNodeView treeNode(Organizations organization, UserInfo currentUser,
                                  Set<String> tenantOrganizationIds) {
        boolean expanded = isRoot(organization, currentUser, tenantOrganizationIds);
        return new TreeNodeView(
                organization.getId(),
                organization.getOrgCode(),
                organization.getOrgName(),
                organization.getCodePath(),
                organization.getNamePath(),
                organization.getParentId(),
                organization.getParentCode(),
                organization.getParentName(),
                expanded,
                !expanded,
                view(organization));
    }

    private boolean isRoot(Organizations organization, UserInfo currentUser,
                           Set<String> tenantOrganizationIds) {
        return isRootParent(organization.getParentId(), organization.getId(),
                currentUser.getInstId())
                || !tenantOrganizationIds.contains(organization.getParentId());
    }

    private boolean isRootParent(String parentId, String id, String instId) {
        return isRootMarker(parentId, id, instId) || isSelfParent(parentId, id, instId);
    }

    private boolean isRootMarker(String parentId, String id, String instId) {
        if (parentId == null
                || parentId.isBlank()
                || "0".equalsIgnoreCase(parentId)
                || "-1".equalsIgnoreCase(parentId)) {
            return true;
        }
        return id != null && id.equalsIgnoreCase(instId);
    }

    private boolean isSelfParent(String parentId, String id, String instId) {
        return parentId != null && id != null
                && id.equalsIgnoreCase(parentId)
                && !id.equalsIgnoreCase(instId);
    }

    private Organizations requireParent(String parentId, UserInfo currentUser) {
        Organizations parent = organizationsService.get(parentId, currentUser.getInstId());
        if (parent == null) {
            throw new ValidationException("ORGANIZATION_PARENT_NOT_FOUND",
                    "The parent organization was not found in this institution: " + parentId);
        }
        scopeGuard.requireOrganizationScope(currentUser, parent.getId());
        return parent;
    }

    private boolean isSelfOrDescendant(Organizations parent, Organizations organization) {
        String codePath = organization.getCodePath();
        String parentCodePath = parent.getCodePath();
        if (codePath != null && !codePath.isBlank()
                && parentCodePath != null && !parentCodePath.isBlank()) {
            String prefix = codePath.endsWith("/") ? codePath : codePath + "/";
            return parentCodePath.equals(codePath) || parentCodePath.startsWith(prefix);
        }
        Organizations current = parent;
        for (int depth = 0; current != null && depth < MAX_HIERARCHY_DEPTH; depth++) {
            if (organization.getId().equalsIgnoreCase(current.getId())) {
                return true;
            }
            current = current.getParentId() == null
                    ? null : organizationsService.get(current.getParentId(),
                    organization.getInstId());
        }
        return false;
    }

    private List<Organizations> readOrganizations(MultipartFile excelFile,
                                                  UserInfo currentUser) {
        try (InputStream inputStream = excelFile.getInputStream();
             Workbook workbook = WorkbookFactory.create(inputStream)) {
            List<Organizations> organizations = new ArrayList<>();
            for (int sheetIndex = 0; sheetIndex < workbook.getNumberOfSheets(); sheetIndex++) {
                Sheet sheet = workbook.getSheetAt(sheetIndex);
                for (int rowIndex = 3; rowIndex <= sheet.getLastRowNum(); rowIndex++) {
                    Row row = sheet.getRow(rowIndex);
                    if (row != null) {
                        organizations.add(buildOrganization(row, currentUser));
                    }
                }
            }
            return organizations;
        } catch (IOException exception) {
            throw new ValidationException("ORGANIZATION_IMPORT_READ_FAILED",
                    "The organization import workbook could not be read", exception);
        }
    }

    private Organizations buildOrganization(Row row, UserInfo currentUser) {
        Organizations organization = new Organizations();
        organization.setParentId(ExcelUtils.getValue(row, 0));
        organization.setParentName(ExcelUtils.getValue(row, 1));
        organization.setId(ExcelUtils.getValue(row, 2));
        organization.setOrgName(ExcelUtils.getValue(row, 3));
        organization.setFullName(ExcelUtils.getValue(row, 4));
        organization.setCodePath(ExcelUtils.getValue(row, 5));
        organization.setNamePath(ExcelUtils.getValue(row, 6));
        organization.setType(ExcelUtils.getValue(row, 7));
        organization.setDivision(ExcelUtils.getValue(row, 8));
        organization.setLevel(parseInt(ExcelUtils.getValue(row, 9), 1));
        organization.setSortIndex(parseInt(ExcelUtils.getValue(row, 10), 1));
        organization.setContact(ExcelUtils.getValue(row, 11));
        organization.setPhone(ExcelUtils.getValue(row, 12));
        organization.setEmail(ExcelUtils.getValue(row, 13));
        organization.setFax(ExcelUtils.getValue(row, 14));
        organization.setCountry(ExcelUtils.getValue(row, 15));
        organization.setRegion(ExcelUtils.getValue(row, 16));
        organization.setLocality(ExcelUtils.getValue(row, 17));
        organization.setPostalCode(ExcelUtils.getValue(row, 19));
        organization.setDescription(ExcelUtils.getValue(row, 20));
        organization.setStatus(1);
        organization.setInstId(currentUser.getInstId());
        return organization;
    }

    private int parseInt(String value, int fallback) {
        return value == null || value.isBlank() ? fallback : Integer.parseInt(value);
    }

    private void validateExcelName(MultipartFile excelFile) {
        String filename = excelFile.getOriginalFilename();
        String lower = filename == null ? "" : filename.toLowerCase();
        if (!lower.endsWith(".xls") && !lower.endsWith(".xlsx")) {
            throw new ValidationException("EXCEL_FILE_TYPE",
                    "Only .xls and .xlsx files are supported");
        }
    }

    private void applyPage(Organizations entity, Integer pageNumber, Integer pageSize,
                           String sortKey, String sortOrder, Integer rows, Integer startRow) {
        if (pageNumber != null) {
            entity.setPageNumber(pageNumber);
        }
        if (pageSize != null) {
            entity.setPageSize(pageSize);
        } else if (rows != null) {
            entity.setRows(rows);
        }
        if (startRow != null) {
            entity.setStartRow(startRow);
        }
        entity.setSortKey(sortKey);
        entity.setSortOrder(sortOrder);
    }
}
