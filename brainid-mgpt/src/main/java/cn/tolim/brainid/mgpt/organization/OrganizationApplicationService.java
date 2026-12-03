package cn.tolim.brainid.mgpt.organization;

import cn.tolim.brainid.mgpt.support.AdminDtoMapper;
import cn.tolim.brainid.mgpt.support.PageResult;
import cn.tolim.brainid.communal.core.constant.auth.ConstsAct;
import cn.tolim.brainid.communal.core.constant.auth.ConstsActResult;
import cn.tolim.brainid.communal.core.constant.auth.ConstsEntryType;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.core.util.io.ExcelUtils;
import cn.tolim.brainid.communal.data.authz.decision.AuthorizationVersionService;
import cn.tolim.brainid.communal.data.history.service.HistorySystemLogsService;
import cn.tolim.brainid.communal.data.idm.entity.Organizations;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.jpa.entity.JpaPageResults;
import cn.tolim.brainid.communal.data.jpa.query.Query;
import cn.tolim.brainid.communal.data.organization.service.OrganizationsService;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.TreeSet;

@Service
public class OrganizationApplicationService {

    private final OrganizationsService organizationsService;
    private final HistorySystemLogsService systemLogs;
    private final AuthorizationVersionService versionService;
    private final AdminDtoMapper dtoMapper;

    public OrganizationApplicationService(OrganizationsService organizationsService,
                                          HistorySystemLogsService systemLogs,
                                          AuthorizationVersionService versionService,
                                          AdminDtoMapper dtoMapper) {
        this.organizationsService = organizationsService;
        this.systemLogs = systemLogs;
        this.versionService = versionService;
        this.dtoMapper = dtoMapper;
    }

    @Transactional(readOnly = true)
    public PageResult<OrganizationView> fetch(OrganizationQuery query, UserInfo currentUser) {
        Organizations entity = toEntity(query, currentUser);
        JpaPageResults<Organizations> results = organizationsService.fetchPageResults(entity);
        return PageResult.from(results, this::view);
    }

    @Transactional(readOnly = true)
    public List<OrganizationView> query(OrganizationQuery query, UserInfo currentUser) {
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
        return entity;
    }

    @Transactional
    public void create(OrganizationView request, UserInfo currentUser) {
        Organizations entity = entity(request);
        entity.setInstId(currentUser.getInstId());
        if (!organizationsService.insert(entity)) {
            throw new ValidationException("ORGANIZATION_CREATE_FAILED",
                    "Organization could not be created");
        }
        versionService.bumpTenant(currentUser.getInstId());
        systemLogs.insert(ConstsEntryType.ORGANIZATION, entity, ConstsAct.CREATE,
                ConstsActResult.SUCCESS, currentUser);
    }

    @Transactional
    public void update(OrganizationView request, UserInfo currentUser) {
        requireOrganization(request.id(), currentUser);
        Organizations entity = entity(request);
        entity.setInstId(currentUser.getInstId());
        if (!organizationsService.update(entity)) {
            throw new ValidationException("ORGANIZATION_UPDATE_FAILED",
                    "Organization could not be updated");
        }
        versionService.bumpTenant(currentUser.getInstId());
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
        if (!organizationsService.deleteBatch(ids, currentUser.getInstId())) {
            throw new ValidationException("ORGANIZATION_DELETE_FAILED",
                    "Organizations could not be deleted");
        }
        versionService.bumpTenant(currentUser.getInstId());
        systemLogs.insert(ConstsEntryType.ORGANIZATION, ids, ConstsAct.DELETE,
                ConstsActResult.SUCCESS, currentUser);
    }

    @Transactional(readOnly = true)
    public TreeAttributesView tree(UserInfo currentUser) {
        List<Organizations> organizations = organizationsService.query(
                Query.builder().eq("instid", currentUser.getInstId()));
        List<TreeNodeView> nodes = new ArrayList<>();
        TreeNodeView root = null;
        for (Organizations organization : organizations) {
            TreeNodeView node = treeNode(organization, currentUser);
            nodes.add(node);
            if (isRoot(organization, currentUser)) {
                root = node;
            }
        }
        return new TreeAttributesView(root, nodes, nodes.size());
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
        if (!organizationsService.insertBatch(unique)) {
            throw new ValidationException("ORGANIZATION_IMPORT_FAILED",
                    "Organizations could not be imported");
        }
        versionService.bumpTenant(currentUser.getInstId());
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

    private TreeNodeView treeNode(Organizations organization, UserInfo currentUser) {
        boolean expanded = isRoot(organization, currentUser);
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

    private boolean isRoot(Organizations organization, UserInfo currentUser) {
        String parentId = organization.getParentId();
        return parentId == null
                || "0".equalsIgnoreCase(parentId)
                || "-1".equalsIgnoreCase(parentId)
                || organization.getId().equalsIgnoreCase(currentUser.getInstId())
                || organization.getId().equalsIgnoreCase(parentId);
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
