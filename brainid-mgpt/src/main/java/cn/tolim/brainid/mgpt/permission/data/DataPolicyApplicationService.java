package cn.tolim.brainid.mgpt.permission.data;

import cn.tolim.brainid.communal.core.constant.auth.ConstsAct;
import cn.tolim.brainid.communal.core.constant.auth.ConstsActResult;
import cn.tolim.brainid.communal.core.constant.auth.ConstsEntryType;
import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.apps.entity.Apps;
import cn.tolim.brainid.communal.data.apps.service.AppsService;
import cn.tolim.brainid.communal.data.authz.data.DataPolicy;
import cn.tolim.brainid.communal.data.authz.data.DataPolicyMapper;
import cn.tolim.brainid.communal.data.authz.decision.AttributeValue;
import cn.tolim.brainid.communal.data.authz.decision.AuthorizationVersionService;
import cn.tolim.brainid.communal.data.authz.decision.ColumnMask;
import cn.tolim.brainid.communal.data.authz.decision.ColumnMaskStrategy;
import cn.tolim.brainid.communal.data.authz.decision.DataScope;
import cn.tolim.brainid.communal.data.authz.decision.FilterOperator;
import cn.tolim.brainid.communal.data.authz.decision.RowFilterNode;
import cn.tolim.brainid.communal.data.history.service.HistorySystemLogsService;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.idm.service.GroupsService;
import cn.tolim.brainid.communal.data.idm.service.UserInfoService;
import cn.tolim.brainid.communal.data.permissions.entity.Roles;
import cn.tolim.brainid.communal.data.permissions.service.RolesService;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

@Service
public class DataPolicyApplicationService {

    private static final int MAX_CONDITION_VALUES = 2000;
    private static final int MAX_PAGE_SIZE = 100;
    private static final Pattern DATASET_PATTERN =
            Pattern.compile("^[a-z][a-z0-9_]{1,63}$");
    private static final Pattern FIELD_PATTERN =
            Pattern.compile("^[a-zA-Z][a-zA-Z0-9_]{0,63}$");
    private static final Set<String> SUBJECT_FIELDS = Set.of(
            "userId", "username", "displayName", "departmentId", "instId",
            "administrator", "enabled");
    private static final Set<String> CONTEXT_FIELDS =
            Set.of("dataset", "action", "sessionId");

    private final DataPolicyMapper dataPolicyMapper;
    private final AppsService appsService;
    private final UserInfoService userInfoService;
    private final GroupsService groupsService;
    private final RolesService rolesService;
    private final AuthorizationVersionService versionService;
    private final HistorySystemLogsService systemLogsService;
    private final ObjectMapper objectMapper;

    public DataPolicyApplicationService(
            DataPolicyMapper dataPolicyMapper,
            AppsService appsService,
            UserInfoService userInfoService,
            GroupsService groupsService,
            RolesService rolesService,
            AuthorizationVersionService versionService,
            HistorySystemLogsService systemLogsService,
            @Qualifier("adminCompatibilityMapper") ObjectMapper objectMapper) {
        this.dataPolicyMapper = dataPolicyMapper;
        this.appsService = appsService;
        this.userInfoService = userInfoService;
        this.groupsService = groupsService;
        this.rolesService = rolesService;
        this.versionService = versionService;
        this.systemLogsService = systemLogsService;
        this.objectMapper = objectMapper;
    }

    @Transactional(readOnly = true)
    public DataPolicyPageResponse fetch(DataPolicyFetchQuery query, UserInfo currentUser) {
        requireApplication(query.appId(), currentUser);
        int size = query.size() > MAX_PAGE_SIZE ? MAX_PAGE_SIZE : query.size();
        int offset = (query.page() - 1) * size;
        List<DataPolicy> policies = dataPolicyMapper.findByApp(
                currentUser.getInstId(), query.appId(), query.dataset(), 1, offset, size);
        long records = dataPolicyMapper.countByApp(
                currentUser.getInstId(), query.appId(), query.dataset(), 1);
        int totalPage = (int) ((records + size - 1) / size);
        return new DataPolicyPageResponse(
                query.page(),
                size,
                totalPage,
                totalPage,
                records,
                policies.stream().map(this::toView).toList());
    }

    @Transactional
    public DataPolicyView create(DataPolicyCreateRequest request, UserInfo currentUser) {
        Apps application = requireApplication(request.appId(), currentUser);
        ValidatedPolicy validated = validate(
                request.appId(),
                request.dataset(),
                request.action(),
                request.subjectType(),
                request.subjectId(),
                request.effect(),
                request.priority(),
                request.conditions(),
                request.scope(),
                request.rowFilter(),
                request.columnMasks(),
                request.status(),
                currentUser);
        DataPolicy policy = toEntity(validated, currentUser);
        policy.setInstId(currentUser.getInstId());
        policy.setCreatedBy(currentUser.getId());
        policy.setCreatedDate(LocalDateTime.now());
        if (dataPolicyMapper.insert(policy) != 1) {
            throw new ConflictException("DATA_POLICY_CREATE_FAILED",
                    "The data policy could not be created");
        }
        versionService.bumpApp(currentUser.getInstId(), application.getId());
        systemLogsService.insert(ConstsEntryType.PERMISSION, policy,
                ConstsAct.CREATE, ConstsActResult.SUCCESS, currentUser);
        return toView(policy);
    }

    @Transactional
    public DataPolicyView update(DataPolicyUpdateRequest request, UserInfo currentUser) {
        DataPolicy existing = requireDataPolicy(request.id(), currentUser);
        if (!existing.getAppId().equals(request.appId())) {
            throw new ValidationException("DATA_POLICY_APP_IMMUTABLE",
                    "A data policy cannot be moved to another application");
        }
        Apps application = requireApplication(request.appId(), currentUser);
        ValidatedPolicy validated = validate(
                request.appId(),
                request.dataset(),
                request.action(),
                request.subjectType(),
                request.subjectId(),
                request.effect(),
                request.priority(),
                request.conditions(),
                request.scope(),
                request.rowFilter(),
                request.columnMasks(),
                request.status(),
                currentUser);
        DataPolicy policy = toEntity(validated, currentUser);
        policy.setId(existing.getId());
        policy.setInstId(currentUser.getInstId());
        policy.setCreatedBy(existing.getCreatedBy());
        policy.setCreatedDate(existing.getCreatedDate());
        policy.setModifiedBy(currentUser.getId());
        policy.setModifiedDate(LocalDateTime.now());
        if (dataPolicyMapper.updateDataPolicy(policy) != 1) {
            throw new ConflictException("DATA_POLICY_UPDATE_FAILED",
                    "The data policy could not be updated");
        }
        versionService.bumpApp(currentUser.getInstId(), application.getId());
        systemLogsService.insert(ConstsEntryType.PERMISSION, policy,
                ConstsAct.UPDATE, ConstsActResult.SUCCESS, currentUser);
        return toView(dataPolicyMapper.findDataPolicy(policy.getId(), currentUser.getInstId()));
    }

    @Transactional
    public void delete(List<String> ids, UserInfo currentUser) {
        Set<String> appIds = new LinkedHashSet<>();
        for (String id : ids) {
            DataPolicy policy = requireDataPolicy(id, currentUser);
            appIds.add(policy.getAppId());
            if (dataPolicyMapper.deleteDataPolicy(id, currentUser.getInstId()) != 1) {
                throw new ConflictException("DATA_POLICY_DELETE_FAILED",
                        "The data policy could not be deleted: " + id);
            }
        }
        for (String appId : appIds) {
            versionService.bumpApp(currentUser.getInstId(), appId);
        }
        systemLogsService.insert(ConstsEntryType.PERMISSION, ids,
                ConstsAct.DELETE, ConstsActResult.SUCCESS, currentUser);
    }

    public DataPolicyValidateResponse validate(
            DataPolicyValidateRequest request, UserInfo currentUser) {
        List<DataPolicyValidationError> errors = validatePolicy(
                request.dataset(),
                request.action(),
                request.subjectType(),
                request.subjectId(),
                request.priority(),
                request.conditions(),
                request.scope(),
                request.rowFilter(),
                request.columnMasks(),
                request.status());
        if (errors.isEmpty()) {
            requireApplication(request.appId(), currentUser);
            validateSubject(request.appId(), request.subjectType(),
                    request.subjectId(), currentUser);
        }
        return new DataPolicyValidateResponse(errors.isEmpty(), errors);
    }

    private DataPolicy toEntity(ValidatedPolicy validated, UserInfo currentUser) {
        DataPolicy policy = new DataPolicy();
        policy.setAppId(validated.appId());
        policy.setDataset(validated.dataset());
        policy.setScope(validated.scope().name());
        policy.setAction(validated.action());
        policy.setSubjectType(validated.subjectType().name());
        policy.setSubjectId(validated.subjectId());
        policy.setEffect(validated.effect().name());
        policy.setPriority(validated.priority());
        policy.setConditionJson(writeJson(validated.conditions()));
        policy.setRowFilterJson(writeJson(validated.rowFilter()));
        policy.setColumnMasksJson(writeJson(validated.columnMasks()));
        policy.setStatus(validated.status());
        policy.setModifiedBy(currentUser.getId());
        return policy;
    }

    private ValidatedPolicy validate(
            String appId,
            String dataset,
            String action,
            DataPolicySubjectType subjectType,
            String subjectId,
            DataPolicyEffect effect,
            Integer priority,
            List<DataPolicyCondition> conditions,
            DataScope scope,
            RowFilterNode rowFilter,
            List<ColumnMask> columnMasks,
            Integer status,
            UserInfo currentUser) {
        requireApplication(appId, currentUser);
        List<DataPolicyValidationError> errors = validatePolicy(
                dataset, action, subjectType, subjectId, priority, conditions,
                scope, rowFilter, columnMasks, status);
        if (!errors.isEmpty()) {
            DataPolicyValidationError first = errors.getFirst();
            throw new ValidationException("DATA_POLICY_INVALID",
                    first.field() + " " + first.message());
        }
        String normalizedSubjectId = validateSubject(
                appId, subjectType, subjectId, currentUser);
        return new ValidatedPolicy(
                appId,
                dataset,
                action == null || action.isBlank() ? "*" : action,
                subjectType,
                normalizedSubjectId,
                effect == null ? DataPolicyEffect.ALLOW : effect,
                priority == null ? 100 : priority,
                conditions == null ? List.of() : List.copyOf(conditions),
                scope,
                rowFilter,
                columnMasks == null ? List.of() : List.copyOf(columnMasks),
                status == null ? 1 : status);
    }

    private List<DataPolicyValidationError> validatePolicy(
            String dataset,
            String action,
            DataPolicySubjectType subjectType,
            String subjectId,
            Integer priority,
            List<DataPolicyCondition> conditions,
            DataScope scope,
            RowFilterNode rowFilter,
            List<ColumnMask> columnMasks,
            Integer status) {
        List<DataPolicyValidationError> errors = new ArrayList<>();
        if (dataset == null || !DATASET_PATTERN.matcher(dataset).matches()) {
            errors.add(new DataPolicyValidationError(
                    "dataset", "must match " + DATASET_PATTERN.pattern()));
        }
        if (action != null && action.length() > 20) {
            errors.add(new DataPolicyValidationError(
                    "action", "must not exceed 20 characters"));
        }
        if (subjectType == null) {
            errors.add(new DataPolicyValidationError(
                    "subjectType", "must not be null"));
        }
        if (subjectId == null || subjectId.isBlank()) {
            errors.add(new DataPolicyValidationError(
                    "subjectId", "must not be blank"));
        }
        if (priority != null && priority < 0) {
            errors.add(new DataPolicyValidationError(
                    "priority", "must not be negative"));
        }
        if (status != null && status != 1 && status != 9) {
            errors.add(new DataPolicyValidationError(
                    "status", "must be 1 or 9"));
        }
        if (scope == null) {
            errors.add(new DataPolicyValidationError(
                    "scope", "must not be null"));
        } else {
            if (scope == DataScope.NONE && rowFilter != null) {
                errors.add(new DataPolicyValidationError(
                        "rowFilter", "must be null when scope is NONE"));
            }
            if (scope == DataScope.CUSTOM && rowFilter == null) {
                errors.add(new DataPolicyValidationError(
                        "rowFilter", "is required when scope is CUSTOM"));
            }
        }
        validateConditions(conditions, errors);
        if (rowFilter != null) {
            ValueCounter counter = new ValueCounter();
            validateRowFilter(rowFilter, "rowFilter", counter, errors);
        }
        validateColumnMasks(columnMasks, errors);
        return errors;
    }

    private void validateConditions(
            List<DataPolicyCondition> conditions,
            List<DataPolicyValidationError> errors) {
        if (conditions == null) {
            return;
        }
        int values = 0;
        for (int index = 0; index < conditions.size(); index++) {
            DataPolicyCondition condition = conditions.get(index);
            if (condition == null) {
                errors.add(new DataPolicyValidationError(
                        "conditions[" + index + "]", "must not be null"));
                continue;
            }
            if (condition.field() == null
                    || !FIELD_PATTERN.matcher(condition.field()).matches()) {
                errors.add(new DataPolicyValidationError(
                        "conditions[" + index + "].field", "has an invalid format"));
            } else if (!fieldAllowed(condition.source(), condition.field())) {
                errors.add(new DataPolicyValidationError(
                        "conditions[" + index + "].field",
                        "is not supported for source " + condition.source()));
            }
            if (condition.op() == null) {
                errors.add(new DataPolicyValidationError(
                        "conditions[" + index + "].op", "must not be null"));
            }
            if (condition.values() == null || condition.values().isEmpty()) {
                errors.add(new DataPolicyValidationError(
                        "conditions[" + index + "].values", "must not be empty"));
            } else {
                values += condition.values().size();
                validateValueTypes(condition.values(),
                        "conditions[" + index + "].values", errors);
            }
        }
        if (values > MAX_CONDITION_VALUES) {
            errors.add(new DataPolicyValidationError(
                    "conditions", "must contain at most " + MAX_CONDITION_VALUES
                            + " values"));
        }
    }

    private boolean fieldAllowed(DataPolicyConditionSource source, String field) {
        if (source == null) {
            return false;
        }
        return switch (source) {
            case SUBJECT -> SUBJECT_FIELDS.contains(field);
            case RESOURCE -> true;
            case CONTEXT -> CONTEXT_FIELDS.contains(field);
        };
    }

    private void validateValueTypes(
            List<AttributeValue> values,
            String field,
            List<DataPolicyValidationError> errors) {
        for (int index = 0; index < values.size(); index++) {
            AttributeValue value = values.get(index);
            if (value == null) {
                errors.add(new DataPolicyValidationError(
                        field + "[" + index + "]", "must not be null"));
            }
        }
    }

    private void validateRowFilter(
            RowFilterNode node,
            String field,
            ValueCounter counter,
            List<DataPolicyValidationError> errors) {
        if (node.all() != null) {
            for (int index = 0; index < node.all().size(); index++) {
                validateRowFilter(node.all().get(index),
                        field + ".all[" + index + "]", counter, errors);
            }
            return;
        }
        if (node.any() != null) {
            for (int index = 0; index < node.any().size(); index++) {
                validateRowFilter(node.any().get(index),
                        field + ".any[" + index + "]", counter, errors);
            }
            return;
        }
        if (node.field() == null || !FIELD_PATTERN.matcher(node.field()).matches()) {
            errors.add(new DataPolicyValidationError(
                    field + ".field", "has an invalid format"));
        }
        if (node.op() == null) {
            errors.add(new DataPolicyValidationError(
                    field + ".op", "must not be null"));
        }
        if (node.values() == null || node.values().isEmpty()) {
            errors.add(new DataPolicyValidationError(
                    field + ".values", "must not be empty"));
        } else {
            counter.add(node.values().size());
            if (counter.value() > MAX_CONDITION_VALUES) {
                errors.add(new DataPolicyValidationError(
                        field + ".values",
                        "must total at most " + MAX_CONDITION_VALUES + " values"));
            }
            validateValueTypes(node.values(), field + ".values", errors);
        }
    }

    private void validateColumnMasks(
            List<ColumnMask> columnMasks,
            List<DataPolicyValidationError> errors) {
        if (columnMasks == null) {
            return;
        }
        Set<String> columns = new LinkedHashSet<>();
        for (int index = 0; index < columnMasks.size(); index++) {
            ColumnMask mask = columnMasks.get(index);
            String field = "columnMasks[" + index + "]";
            if (mask == null) {
                errors.add(new DataPolicyValidationError(field, "must not be null"));
                continue;
            }
            if (mask.column() == null || mask.column().isBlank()) {
                errors.add(new DataPolicyValidationError(
                        field + ".column", "must not be blank"));
            } else if (!columns.add(mask.column())) {
                errors.add(new DataPolicyValidationError(
                        field + ".column", "must be unique"));
            }
            if (mask.strategy() == null) {
                errors.add(new DataPolicyValidationError(
                        field + ".strategy", "must not be null"));
                continue;
            }
            if ((mask.strategy() == ColumnMaskStrategy.MASK
                    || mask.strategy() == ColumnMaskStrategy.PARTIAL)
                    && (mask.mask() == null || mask.mask().isEmpty())) {
                errors.add(new DataPolicyValidationError(
                        field + ".mask", "is required for " + mask.strategy()));
            }
            if (mask.strategy() == ColumnMaskStrategy.PARTIAL
                    && (mask.keepPrefix() == null || mask.keepSuffix() == null)) {
                errors.add(new DataPolicyValidationError(
                        field, "PARTIAL requires keepPrefix and keepSuffix"));
            }
            if (mask.keepPrefix() != null && mask.keepPrefix() < 0) {
                errors.add(new DataPolicyValidationError(
                        field + ".keepPrefix", "must not be negative"));
            }
            if (mask.keepSuffix() != null && mask.keepSuffix() < 0) {
                errors.add(new DataPolicyValidationError(
                        field + ".keepSuffix", "must not be negative"));
            }
        }
    }

    private String validateSubject(
            String appId,
            DataPolicySubjectType subjectType,
            String subjectId,
            UserInfo currentUser) {
        if (subjectType == null) {
            throw new ValidationException("DATA_POLICY_INVALID",
                    "subjectType must not be null");
        }
        if (subjectType == DataPolicySubjectType.ALL) {
            if (!"*".equals(subjectId)) {
                throw new ValidationException("DATA_POLICY_INVALID",
                        "subjectId must be '*' for subjectType ALL");
            }
            return "*";
        }
        if (subjectType == DataPolicySubjectType.USER
                && userInfoService.get(subjectId, currentUser.getInstId()) == null) {
            throw new NotFoundException("USER_NOT_FOUND",
                    "User was not found: " + subjectId);
        }
        if (subjectType == DataPolicySubjectType.GROUP
                && groupsService.get(subjectId, currentUser.getInstId()) == null) {
            throw new NotFoundException("GROUP_NOT_FOUND",
                    "Group was not found: " + subjectId);
        }
        if (subjectType == DataPolicySubjectType.ROLE) {
            Roles role = rolesService.get(subjectId, currentUser.getInstId());
            if (role == null) {
                throw new NotFoundException("ROLE_NOT_FOUND",
                        "Role was not found: " + subjectId);
            }
            if (!appId.equals(role.getAppId())) {
                throw new ValidationException("DATA_POLICY_INVALID",
                        "Role must belong to the requested application");
            }
        }
        return subjectId;
    }

    private Apps requireApplication(String appId, UserInfo currentUser) {
        Apps application = appsService.get(appId);
        if (application == null
                || !currentUser.getInstId().equals(application.getInstId())) {
            throw new NotFoundException("APPLICATION_NOT_FOUND",
                    "Application was not found: " + appId);
        }
        return application;
    }

    private DataPolicy requireDataPolicy(String id, UserInfo currentUser) {
        DataPolicy policy = dataPolicyMapper.findDataPolicy(id, currentUser.getInstId());
        if (policy == null || policy.getStatus() != 1) {
            throw new NotFoundException("DATA_POLICY_NOT_FOUND",
                    "Data policy was not found: " + id);
        }
        return policy;
    }

    private DataPolicyView toView(DataPolicy policy) {
        return new DataPolicyView(
                policy.getId(),
                policy.getInstId(),
                policy.getAppId(),
                policy.getDataset(),
                policy.getAction(),
                DataPolicySubjectType.valueOf(policy.getSubjectType()),
                policy.getSubjectId(),
                DataPolicyEffect.valueOf(policy.getEffect()),
                policy.getPriority(),
                readConditions(policy.getConditionJson()),
                DataScope.valueOf(policy.getScope()),
                read(policy.getRowFilterJson(), RowFilterNode.class),
                readColumnMasks(policy.getColumnMasksJson()),
                policy.getStatus(),
                policy.getCreatedBy(),
                offset(policy.getCreatedDate()),
                policy.getModifiedBy(),
                offset(policy.getModifiedDate()));
    }

    private List<DataPolicyCondition> readConditions(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            List<DataPolicyCondition> conditions = objectMapper.readValue(
                    json, new TypeReference<>() {
                    });
            return conditions == null ? List.of() : List.copyOf(conditions);
        } catch (JacksonException exception) {
            throw new IllegalStateException("Stored data policy conditions are invalid",
                    exception);
        }
    }

    private List<ColumnMask> readColumnMasks(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        List<ColumnMask> masks = read(json, new TypeReference<>() {
        });
        return masks == null ? List.of() : List.copyOf(masks);
    }

    private <T> T read(String json, Class<T> type) {
        if (json == null || json.isBlank()) {
            return null;
        }
        try {
            return objectMapper.readValue(json, type);
        } catch (JacksonException exception) {
            throw new IllegalStateException("Stored data policy JSON is invalid", exception);
        }
    }

    private <T> T read(String json, TypeReference<T> type) {
        try {
            return objectMapper.readValue(json, type);
        } catch (JacksonException exception) {
            throw new IllegalStateException("Stored data policy JSON is invalid", exception);
        }
    }

    private String writeJson(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof List<?> list && list.isEmpty()) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JacksonException exception) {
            throw new IllegalStateException("Unable to serialize data policy JSON",
                    exception);
        }
    }

    private static OffsetDateTime offset(LocalDateTime dateTime) {
        return dateTime == null
                ? null
                : dateTime.atZone(ZoneId.systemDefault()).toOffsetDateTime();
    }

    private record ValidatedPolicy(
            String appId,
            String dataset,
            String action,
            DataPolicySubjectType subjectType,
            String subjectId,
            DataPolicyEffect effect,
            int priority,
            List<DataPolicyCondition> conditions,
            DataScope scope,
            RowFilterNode rowFilter,
            List<ColumnMask> columnMasks,
            int status) {
    }

    private static final class ValueCounter {

        private int value;

        void add(int count) {
            value += count;
        }

        int value() {
            return value;
        }
    }
}
