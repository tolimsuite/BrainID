package cn.tolim.brainid.mgpt.identity;

import cn.tolim.brainid.communal.data.account.service.PasswordPolicyValidatorService;
import cn.tolim.brainid.communal.data.eventsourcing.ActorResolver;
import cn.tolim.brainid.communal.data.eventsourcing.user.UserCommandService;
import cn.tolim.brainid.mgpt.authorization.ConsoleScopeGuard;
import cn.tolim.brainid.mgpt.support.AdminDtoMapper;
import cn.tolim.brainid.mgpt.support.PageResult;
import cn.tolim.brainid.communal.core.constant.auth.ConstsAct;
import cn.tolim.brainid.communal.core.constant.auth.ConstsActResult;
import cn.tolim.brainid.communal.core.constant.auth.ConstsEntryType;
import cn.tolim.brainid.communal.core.constant.auth.ConstsPasswordSetType;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.core.util.codec.JsonUtils;
import cn.tolim.brainid.communal.core.util.io.ExcelUtils;
import cn.tolim.brainid.communal.data.account.entity.ChangePassword;
import cn.tolim.brainid.communal.data.app.entity.FileUpload;
import cn.tolim.brainid.communal.data.app.service.FileUploadService;
import cn.tolim.brainid.communal.data.common.entity.WebContext;
import cn.tolim.brainid.communal.data.history.service.HistorySystemLogsService;
import cn.tolim.brainid.communal.data.idm.entity.Organizations;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.idm.service.UserInfoService;
import cn.tolim.brainid.communal.data.idm.usertag.UserTag;
import cn.tolim.brainid.communal.data.idm.usertag.UserTagStore;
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

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;

@Service
public class UserApplicationService {

    private final UserInfoService userInfoService;
    private final FileUploadService fileUploadService;
    private final HistorySystemLogsService systemLogs;
    private final AdminDtoMapper dtoMapper;
    private final ConsoleScopeGuard scopeGuard;
    private final OrganizationsService organizationsService;
    private final UserCommandService userCommandService;
    private final ActorResolver actorResolver;
    private final PasswordPolicyValidatorService passwordPolicyValidatorService;
    private final UserTagStore userTagStore;

    public UserApplicationService(UserInfoService userInfoService,
                                  FileUploadService fileUploadService,
                                  HistorySystemLogsService systemLogs,
                                  AdminDtoMapper dtoMapper,
                                  ConsoleScopeGuard scopeGuard,
                                  OrganizationsService organizationsService,
                                  UserCommandService userCommandService,
                                  ActorResolver actorResolver,
                                  PasswordPolicyValidatorService passwordPolicyValidatorService,
                                  UserTagStore userTagStore) {
        this.userInfoService = userInfoService;
        this.fileUploadService = fileUploadService;
        this.systemLogs = systemLogs;
        this.dtoMapper = dtoMapper;
        this.scopeGuard = scopeGuard;
        this.organizationsService = organizationsService;
        this.userCommandService = userCommandService;
        this.actorResolver = actorResolver;
        this.passwordPolicyValidatorService = passwordPolicyValidatorService;
        this.userTagStore = userTagStore;
    }

    @Transactional(readOnly = true)
    public PageResult<UserView> fetch(UserQuery query, UserInfo currentUser) {
        boolean instanceAdmin = scopeGuard.isInstanceAdmin(currentUser);
        if (!instanceAdmin || StringUtils.isNotBlank(query.tagId())) {
            return fetchScoped(query, currentUser, instanceAdmin);
        }
        UserInfo entity = toEntity(query, currentUser);
        JpaPageResults<UserInfo> results = userInfoService.fetchPageResults(entity);
        Map<String, Organizations> organizations = organizationIndex(
                results.getRows(), currentUser.getInstId());
        return PageResult.from(results, user -> view(user, organizations));
    }

    @Transactional(readOnly = true)
    public void query(UserQuery query, UserInfo currentUser) {
        userInfoService.query(toEntity(query, currentUser));
    }

    @Transactional(readOnly = true)
    public UserView get(String id, UserInfo currentUser) {
        UserInfo user = userInfoService.get(id, currentUser.getInstId());
        if (user == null) {
            throw new NotFoundException("USER_NOT_FOUND", "User was not found: " + id);
        }
        scopeGuard.requireUserScope(currentUser, user);
        user.trans();
        return view(user, organizationIndex(List.of(user), currentUser.getInstId()));
    }

    @Transactional(readOnly = true)
    public UserView getByUsername(String username, UserInfo currentUser) {
        UserInfo user = userInfoService.findByUsernameAndInstId(username,
                currentUser.getInstId());
        if (user == null) {
            throw new NotFoundException("USER_NOT_FOUND",
                    "User was not found: " + username);
        }
        scopeGuard.requireUserScope(currentUser, user);
        user.trans();
        return view(user, organizationIndex(List.of(user), currentUser.getInstId()));
    }

    @Transactional
    public void create(UserView request, UserInfo currentUser) {
        UserInfo user = entity(request);
        user.setId(WebContext.genId());
        user.setInstId(currentUser.getInstId());
        user.setOrgId(assignOrganization(request.orgId(), currentUser, null));
        attachPicture(user, currentUser);
        // The command path only accepts the encoded credential, never the request's plaintext.
        userInfoService.passwordEncoder(user);
        userCommandService.create(currentUser.getInstId(), user, actorResolver.resolve());

        systemLogs.insert(ConstsEntryType.USERINFO, user, ConstsAct.CREATE,
                ConstsActResult.SUCCESS, currentUser);
    }

    @Transactional
    public void update(UserView request, UserInfo currentUser) {
        UserInfo existing = userInfoService.get(request.id(), currentUser.getInstId());
        if (existing == null) {
            throw new NotFoundException("USER_NOT_FOUND",
                    "User was not found: " + request.id());
        }
        scopeGuard.requireUserScope(currentUser, existing);
        UserInfo user = entity(request);
        if (!Objects.equals(existing.getEmail(), user.getEmail())) {
            user.setEmailVerified(0);
        }
        if (!Objects.equals(existing.getMobile(), user.getMobile())) {
            user.setMobileVerified(0);
        }
        convertExtraAttribute(user);
        user.setInstId(currentUser.getInstId());
        user.setOrgId(assignOrganization(request.orgId(), currentUser, existing.getOrgId()));
        attachPicture(user, currentUser);
        // The mapped update path has always dropped request credentials; only a password command may change them.
        user.clearPassword();
        userCommandService.update(currentUser.getInstId(), existing, user,
                actorResolver.resolve());

        systemLogs.insert(ConstsEntryType.USERINFO, user, ConstsAct.UPDATE,
                ConstsActResult.SUCCESS, currentUser);
    }

    @Transactional
    public void delete(List<String> ids, UserInfo currentUser) {
        for (String id : ids) {
            UserInfo existing = userInfoService.get(id, currentUser.getInstId());
            if (existing == null) {
                throw new NotFoundException("USER_NOT_FOUND", "User was not found: " + id);
            }
            scopeGuard.requireUserScope(currentUser, existing);
        }
        userCommandService.delete(currentUser.getInstId(), ids, actorResolver.resolve());

        systemLogs.insert(ConstsEntryType.USERINFO, ids, ConstsAct.DELETE,
                ConstsActResult.SUCCESS, currentUser);
    }

    @Transactional(readOnly = true)
    public String randomPassword() {
        return userInfoService.randomPassword();
    }

    @Transactional
    public void changePassword(UserChangePasswordRequest request, UserInfo currentUser) {
        if (StringUtils.isBlank(request.id())) {
            throw new ValidationException("USER_ID_REQUIRED", "User id is required");
        }
        UserInfo target = userInfoService.get(request.id(), currentUser.getInstId());
        if (target == null) {
            throw new NotFoundException("USER_NOT_FOUND",
                    "User was not found: " + request.id());
        }
        scopeGuard.requireUserScope(currentUser, target);
        ChangePassword changePassword = dtoMapper.entity(request, ChangePassword.class);
        changePassword.setInstId(currentUser.getInstId());
        changePassword.setPasswordSetType(ConstsPasswordSetType.PASSWORD_NORMAL);
        if (!passwordPolicyValidatorService.validator(changePassword)) {
            throw new ValidationException("PASSWORD_CHANGE_FAILED",
                    "Password could not be changed");
        }
        userInfoService.passwordEncoder(changePassword);
        userCommandService.changePassword(currentUser.getInstId(), target, changePassword,
                actorResolver.resolve());
        systemLogs.insert(ConstsEntryType.USERINFO, changePassword,
                ConstsAct.CHANGE_PASSWORD, ConstsActResult.SUCCESS, currentUser);
    }

    @Transactional
    public void updateStatus(UserQuery request, UserInfo currentUser) {
        UserInfo loaded = userInfoService.get(request.id(), currentUser.getInstId());
        if (loaded == null) {
            throw new NotFoundException("USER_NOT_FOUND",
                    "User was not found: " + request.id());
        }
        scopeGuard.requireUserScope(currentUser, loaded);
        UserInfo user = toEntity(request, currentUser);
        user.setUsername(loaded.getUsername());
        user.setDisplayName(loaded.getDisplayName());
        userCommandService.updateStatus(currentUser.getInstId(), loaded, user.getStatus(),
                actorResolver.resolve());

        systemLogs.insert(ConstsEntryType.USERINFO, user,
                ConstsAct.statusActon.get(user.getStatus()),
                ConstsActResult.SUCCESS, currentUser);
    }

    @Transactional
    public void updateAuthenticationType(UserView request, UserInfo currentUser) {
        UserInfo existing = userInfoService.get(request.id(), currentUser.getInstId());
        if (existing == null) {
            throw new NotFoundException("USER_NOT_FOUND",
                    "User was not found: " + request.id());
        }
        scopeGuard.requireUserScope(currentUser, existing);
        UserInfo user = entity(request);
        user.setInstId(currentUser.getInstId());
        userCommandService.updateAuthnType(currentUser.getInstId(), existing,
                user.getAuthnType(), actorResolver.resolve());
    }

    @Transactional
    public void importUsers(UserImportForm form, UserInfo currentUser) {
        MultipartFile excelFile = form.excelFile();
        if (excelFile == null || excelFile.isEmpty()) {
            throw new ValidationException("EXCEL_FILE_REQUIRED",
                    "An Excel file is required");
        }
        validateExcelName(excelFile);
        List<UserInfo> users = readUsers(excelFile, currentUser);
        if (users.isEmpty()) {
            throw new ValidationException("USER_IMPORT_EMPTY",
                    "The import workbook contains no user rows");
        }
        List<UserInfo> unique = users.stream()
                .collect(java.util.stream.Collectors.collectingAndThen(
                        java.util.stream.Collectors.toCollection(
                                () -> new TreeSet<>(Comparator.comparing(UserInfo::getUsername))),
                        ArrayList::new));
        userCommandService.importUsers(currentUser.getInstId(), unique, actorResolver.resolve());
    }

    private PageResult<UserView> fetchScoped(UserQuery query, UserInfo currentUser,
                                             boolean instanceAdmin) {
        Set<String> orgIds = instanceAdmin ? null : scopeGuard.orgScopes(currentUser);
        if (orgIds != null && query.orgId() != null && !query.orgId().isBlank()) {
            orgIds = orgIds.contains(query.orgId()) ? Set.of(query.orgId()) : Set.of();
        }
        if (orgIds != null && orgIds.isEmpty()) {
            return emptyPage(query);
        }
        List<UserInfo> users;
        if (StringUtils.isNotBlank(query.tagId())) {
            UserTag tag = userTagStore.findById(query.tagId(), currentUser.getInstId());
            if (tag == null) {
                throw new NotFoundException("USER_TAG_NOT_FOUND",
                        "User tag was not found: " + query.tagId());
            }
            List<String> taggedUserIds = userTagStore.userIdsByTag(
                    currentUser.getInstId(), tag.id());
            if (taggedUserIds.isEmpty()) {
                return emptyPage(query);
            }
            users = userInfoService.query(
                    scopedQuery(query, currentUser, orgIds).in("id", taggedUserIds.toArray()));
        } else {
            users = userInfoService.query(scopedQuery(query, currentUser, orgIds));
        }
        int page = query.pageNumber() == null ? 1 : Math.max(query.pageNumber(), 1);
        int size = query.pageSize() == null || query.pageSize() <= 0 ? 20 : query.pageSize();
        int totalPage = (int) Math.ceil((double) users.size() / size);
        int start = Math.min((page - 1) * size, users.size());
        int end = Math.min(start + size, users.size());
        List<UserInfo> pageUsers = users.subList(start, end);
        Map<String, Organizations> organizations = organizationIndex(
                pageUsers, currentUser.getInstId());
        List<UserView> rows = pageUsers.stream()
                .map(user -> view(user, organizations))
                .toList();
        return new PageResult<>(page, size, totalPage, users.size(), rows);
    }

    private PageResult<UserView> emptyPage(UserQuery query) {
        int page = query.pageNumber() == null ? 1 : Math.max(query.pageNumber(), 1);
        int size = query.pageSize() == null || query.pageSize() <= 0 ? 20 : query.pageSize();
        return new PageResult<>(page, size, 0, 0, List.of());
    }

    private Query scopedQuery(UserQuery query, UserInfo currentUser, Set<String> orgIds) {
        Query scoped = Query.builder()
                .eq("instid", currentUser.getInstId());
        if (orgIds == null) {
            if (StringUtils.isNotBlank(query.orgId())) {
                scoped.eq("orgid", query.orgId());
            }
        } else {
            scoped.in("orgid", orgIds.toArray());
        }
        if (StringUtils.isNotBlank(query.id())) {
            scoped.eq("id", query.id());
        }
        if (StringUtils.isNotBlank(query.username())) {
            scoped.eq("username", query.username());
        }
        if (StringUtils.isNotBlank(query.employeeNumber())) {
            scoped.eq("employeenumber", query.employeeNumber());
        }
        if (StringUtils.isNotBlank(query.userType())) {
            scoped.eq("usertype", query.userType());
        }
        if (StringUtils.isNotBlank(query.departmentId())) {
            scoped.eq("departmentid", query.departmentId());
        }
        if (StringUtils.isNotBlank(query.email())) {
            scoped.eq("email", query.email());
        }
        if (StringUtils.isNotBlank(query.mobile())) {
            scoped.eq("mobile", query.mobile());
        }
        if (query.status() != null) {
            scoped.eq("status", query.status());
        }
        if (StringUtils.isNotBlank(query.displayName())) {
            scoped.like("displayname", "%" + query.displayName() + "%");
        }
        return scoped;
    }

    private String assignOrganization(String requestedOrgId, UserInfo currentUser,
                                      String fallbackOrgId) {
        if (requestedOrgId == null) {
            return fallbackOrgId;
        }
        if (requestedOrgId.isBlank()) {
            return null;
        }
        if (organizationsService.get(requestedOrgId, currentUser.getInstId()) == null) {
            throw new NotFoundException("ORGANIZATION_NOT_FOUND",
                    "Organization was not found: " + requestedOrgId);
        }
        scopeGuard.requireOrganizationScope(currentUser, requestedOrgId);
        return requestedOrgId;
    }

    private UserInfo toEntity(UserQuery query, UserInfo currentUser) {
        UserInfo user = new UserInfo();
        user.setId(query.id());
        user.setUsername(query.username());
        user.setDisplayName(query.displayName());
        user.setEmployeeNumber(query.employeeNumber());
        user.setUserType(query.userType());
        user.setDepartmentId(query.departmentId());
        user.setEmail(query.email());
        user.setMobile(query.mobile());
        user.setOrgId(query.orgId());
        if (query.status() != null) {
            user.setStatus(query.status());
        }
        user.setInstId(currentUser.getInstId());
        applyPage(user, query.pageNumber(), query.pageSize(), query.sortKey(),
                query.sortOrder(), query.rows(), query.startRow());
        return user;
    }

    private UserInfo entity(UserView view) {
        return dtoMapper.entity(view, UserInfo.class);
    }

    private UserView view(UserInfo user, Map<String, Organizations> organizations) {
        Organizations organization = StringUtils.isBlank(user.getOrgId())
                ? null : organizations.get(user.getOrgId());
        if (organization != null) {
            Organizations summary = new Organizations();
            summary.setId(organization.getId());
            summary.setOrgCode(organization.getOrgCode());
            summary.setOrgName(organization.getOrgName());
            summary.setFullName(organization.getFullName());
            summary.setInstId(organization.getInstId());
            user.setDepts(List.of(summary));
        }
        return dtoMapper.view(user, UserView.class);
    }

    private Map<String, Organizations> organizationIndex(List<UserInfo> users, String instId) {
        if (users == null || users.isEmpty()) {
            return Map.of();
        }
        List<String> orgIds = users.stream()
                .map(UserInfo::getOrgId)
                .filter(StringUtils::isNotBlank)
                .distinct()
                .toList();
        if (orgIds.isEmpty()) {
            return Map.of();
        }
        List<Organizations> found = organizationsService.findByIds(orgIds);
        if (found == null) {
            return Map.of();
        }
        Map<String, Organizations> organizations = new HashMap<>();
        for (Organizations organization : found) {
            if (instId.equals(organization.getInstId())) {
                organizations.put(organization.getId(), organization);
            }
        }
        return organizations;
    }

    private void attachPicture(UserInfo user, UserInfo currentUser) {
        if (StringUtils.isBlank(user.getPictureId())) {
            return;
        }
        FileUpload upload = fileUploadService.get(
                user.getPictureId(), currentUser.getInstId());
        if (upload == null
                || !currentUser.getUsername().equals(upload.getCreatedBy())) {
            throw new NotFoundException("PICTURE_UPLOAD_NOT_FOUND",
                    "Picture upload was not found: " + user.getPictureId());
        }
        user.setPicture(upload.getUploaded());
        fileUploadService.delete(user.getPictureId(), currentUser.getInstId());
    }

    private void convertExtraAttribute(UserInfo user) {
        if (user.getExtraAttributeValue() == null) {
            return;
        }
        if (user.getExtraAttributeName() == null) {
            throw new ValidationException("EXTRA_ATTRIBUTE_NAME_REQUIRED",
                    "Extra attribute names are required when values are supplied");
        }
        String[] names = user.getExtraAttributeName().split(",");
        String[] values = user.getExtraAttributeValue().split(",");
        Map<String, String> attributes = new HashMap<>();
        int count = Math.min(names.length, values.length);
        for (int index = 0; index < count; index++) {
            attributes.put(names[index], values[index]);
        }
        user.setExtraAttribute(JsonUtils.toString(attributes));
    }

    private List<UserInfo> readUsers(MultipartFile excelFile, UserInfo currentUser) {
        try (InputStream inputStream = excelFile.getInputStream();
             Workbook workbook = WorkbookFactory.create(inputStream)) {
            List<UserInfo> users = new ArrayList<>();
            for (int sheetIndex = 0; sheetIndex < workbook.getNumberOfSheets(); sheetIndex++) {
                Sheet sheet = workbook.getSheetAt(sheetIndex);
                for (int rowIndex = 3; rowIndex <= sheet.getLastRowNum(); rowIndex++) {
                    Row row = sheet.getRow(rowIndex);
                    if (row != null) {
                        users.add(buildUser(row, currentUser));
                    }
                }
            }
            return users;
        } catch (IOException exception) {
            throw new ValidationException("USER_IMPORT_READ_FAILED",
                    "The user import workbook could not be read", exception);
        }
    }

    private UserInfo buildUser(Row row, UserInfo currentUser) {
        UserInfo user = new UserInfo();
        user.setCreatedDate(new java.util.Date());
        user.setUsername(ExcelUtils.getValue(row, 0));
        user.setPassword(ExcelUtils.getValue(row, 1));
        user.setDisplayName(ExcelUtils.getValue(row, 2));
        user.setFamilyName(ExcelUtils.getValue(row, 3));
        user.setGivenName(ExcelUtils.getValue(row, 4));
        user.setMiddleName(ExcelUtils.getValue(row, 5));
        user.setNickName(ExcelUtils.getValue(row, 6));
        String gender = ExcelUtils.getValue(row, 7);
        user.setGender(gender == null || gender.isBlank() ? 1 : Integer.parseInt(gender));
        user.setPreferredLanguage(ExcelUtils.getValue(row, 8));
        user.setTimeZone(ExcelUtils.getValue(row, 9));
        user.setUserType(ExcelUtils.getValue(row, 10));
        user.setEmployeeNumber(ExcelUtils.getValue(row, 11));
        user.setWindowsAccount(ExcelUtils.getValue(row, 12));
        user.setOrganization(ExcelUtils.getValue(row, 13));
        user.setDivision(ExcelUtils.getValue(row, 14));
        user.setDepartmentId(ExcelUtils.getValue(row, 15));
        user.setDepartment(ExcelUtils.getValue(row, 16));
        user.setCostCenter(ExcelUtils.getValue(row, 17));
        user.setJobTitle(ExcelUtils.getValue(row, 18));
        user.setJobLevel(ExcelUtils.getValue(row, 19));
        user.setManager(ExcelUtils.getValue(row, 20));
        user.setAssistant(ExcelUtils.getValue(row, 21));
        user.setEntryDate(ExcelUtils.getValue(row, 22));
        user.setQuitDate(ExcelUtils.getValue(row, 23));
        user.setWorkCountry(ExcelUtils.getValue(row, 24));
        user.setWorkRegion(ExcelUtils.getValue(row, 25));
        user.setTimeZone(ExcelUtils.getValue(row, 26));
        user.setWorkLocality(ExcelUtils.getValue(row, 27));
        user.setWorkPostalCode(ExcelUtils.getValue(row, 28));
        user.setWorkFax(ExcelUtils.getValue(row, 29));
        user.setWorkPhoneNumber(ExcelUtils.getValue(row, 30));
        user.setWorkEmail(ExcelUtils.getValue(row, 31));
        user.setIdCardNo(ExcelUtils.getValue(row, 33));
        user.setBirthDate(ExcelUtils.getValue(row, 34));
        user.setStartWorkDate(ExcelUtils.getValue(row, 36));
        user.setWebSite(ExcelUtils.getValue(row, 37));
        user.setDefineIm(ExcelUtils.getValue(row, 38));
        user.setHomeCountry(ExcelUtils.getValue(row, 39));
        user.setHomeRegion(ExcelUtils.getValue(row, 40));
        user.setHomeLocality(ExcelUtils.getValue(row, 41));
        user.setHomeStreetAddress(ExcelUtils.getValue(row, 42));
        user.setHomePostalCode(ExcelUtils.getValue(row, 43));
        user.setHomeFax(ExcelUtils.getValue(row, 44));
        user.setHomePhoneNumber(ExcelUtils.getValue(row, 45));
        user.setHomeEmail(ExcelUtils.getValue(row, 46));
        userInfoService.passwordEncoder(user);
        user.setStatus(1);
        user.setInstId(currentUser.getInstId());
        return user;
    }

    private void validateExcelName(MultipartFile excelFile) {
        String filename = excelFile.getOriginalFilename();
        String lower = filename == null ? "" : filename.toLowerCase();
        if (!lower.endsWith(".xls") && !lower.endsWith(".xlsx")) {
            throw new ValidationException("EXCEL_FILE_TYPE",
                    "Only .xls and .xlsx files are supported");
        }
    }

    private void applyPage(UserInfo entity, Integer pageNumber, Integer pageSize,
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