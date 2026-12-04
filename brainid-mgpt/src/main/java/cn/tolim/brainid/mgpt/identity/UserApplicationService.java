package cn.tolim.brainid.mgpt.identity;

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
import cn.tolim.brainid.communal.data.authz.decision.AuthorizationVersionService;
import cn.tolim.brainid.communal.data.common.entity.WebContext;
import cn.tolim.brainid.communal.data.history.service.HistorySystemLogsService;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.idm.service.UserInfoService;
import cn.tolim.brainid.communal.data.jpa.entity.JpaPageResults;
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
import java.util.TreeSet;

@Service
public class UserApplicationService {

    private final UserInfoService userInfoService;
    private final FileUploadService fileUploadService;
    private final HistorySystemLogsService systemLogs;
    private final AuthorizationVersionService versionService;
    private final AdminDtoMapper dtoMapper;

    public UserApplicationService(UserInfoService userInfoService,
                                  FileUploadService fileUploadService,
                                  HistorySystemLogsService systemLogs,
                                  AuthorizationVersionService versionService,
                                  AdminDtoMapper dtoMapper) {
        this.userInfoService = userInfoService;
        this.fileUploadService = fileUploadService;
        this.systemLogs = systemLogs;
        this.versionService = versionService;
        this.dtoMapper = dtoMapper;
    }

    @Transactional(readOnly = true)
    public PageResult<UserView> fetch(UserQuery query, UserInfo currentUser) {
        UserInfo entity = toEntity(query, currentUser);
        JpaPageResults<UserInfo> results = userInfoService.fetchPageResults(entity);
        return PageResult.from(results, this::view);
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
        user.trans();
        return view(user);
    }

    @Transactional(readOnly = true)
    public UserView getByUsername(String username, UserInfo currentUser) {
        UserInfo user = userInfoService.findByUsernameAndInstId(username,
                currentUser.getInstId());
        if (user == null) {
            throw new NotFoundException("USER_NOT_FOUND",
                    "User was not found: " + username);
        }
        user.trans();
        return view(user);
    }

    @Transactional
    public void create(UserView request, UserInfo currentUser) {
        UserInfo user = entity(request);
        user.setId(WebContext.genId());
        user.setInstId(currentUser.getInstId());
        attachPicture(user, currentUser);
        if (!userInfoService.insert(user)) {
            throw new ValidationException("USER_CREATE_FAILED", "User could not be created");
        }
        versionService.bumpTenant(currentUser.getInstId());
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
        UserInfo user = entity(request);
        convertExtraAttribute(user);
        user.setInstId(currentUser.getInstId());
        attachPicture(user, currentUser);
        if (!userInfoService.update(user)) {
            throw new ValidationException("USER_UPDATE_FAILED", "User could not be updated");
        }
        versionService.bumpTenant(currentUser.getInstId());
        systemLogs.insert(ConstsEntryType.USERINFO, user, ConstsAct.UPDATE,
                ConstsActResult.SUCCESS, currentUser);
    }

    @Transactional
    public void delete(List<String> ids, UserInfo currentUser) {
        if (!userInfoService.deleteBatch(ids, currentUser.getInstId())) {
            throw new ValidationException("USER_DELETE_FAILED", "Users could not be deleted");
        }
        versionService.bumpTenant(currentUser.getInstId());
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
        ChangePassword changePassword = dtoMapper.entity(request, ChangePassword.class);
        changePassword.setInstId(currentUser.getInstId());
        changePassword.setPasswordSetType(ConstsPasswordSetType.PASSWORD_NORMAL);
        if (!userInfoService.changePassword(changePassword, true)) {
            throw new ValidationException("PASSWORD_CHANGE_FAILED",
                    "Password could not be changed");
        }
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
        UserInfo user = toEntity(request, currentUser);
        user.setUsername(loaded.getUsername());
        user.setDisplayName(loaded.getDisplayName());
        if (!userInfoService.updateStatus(user)) {
            throw new ValidationException("USER_STATUS_UPDATE_FAILED",
                    "User status could not be updated");
        }
        versionService.bumpTenant(currentUser.getInstId());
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
        UserInfo user = entity(request);
        user.setInstId(currentUser.getInstId());
        if (!userInfoService.updateAuthnType(user)) {
            throw new ValidationException("USER_AUTHENTICATION_TYPE_UPDATE_FAILED",
                    "Authentication type could not be updated");
        }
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
        if (!userInfoService.insertBatch(unique)) {
            throw new ValidationException("USER_IMPORT_FAILED",
                    "Users could not be imported");
        }
        versionService.bumpTenant(currentUser.getInstId());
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

    private UserView view(UserInfo user) {
        return dtoMapper.view(user, UserView.class);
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
