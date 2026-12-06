package cn.tolim.brainid.mgpt.identity;

import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.event.AuditEventPublisher;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.idm.usertag.UserTagStore;
import cn.tolim.brainid.communal.data.idm.userops.UserExportColumn;
import cn.tolim.brainid.communal.data.idm.userops.UserExportCriteria;
import cn.tolim.brainid.communal.data.idm.userops.UserExportRepository;
import cn.tolim.brainid.mgpt.authorization.ConsoleScopeGuard;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

import java.io.BufferedWriter;
import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.UncheckedIOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class UserExportApplicationService {

    private static final String DEFAULT_FIELDS =
            "id,username,displayName,email,mobile,employeeNumber,userType,status";

    private static final String EVENT_TYPE = "USER_EXPORTED";

    private static final String AGGREGATE = "user_export";

    private final UserExportRepository userExportRepository;
    private final UserTagStore userTagStore;
    private final ConsoleScopeGuard scopeGuard;
    private final AuditEventPublisher auditEventPublisher;

    public UserExportApplicationService(UserExportRepository userExportRepository,
                                        UserTagStore userTagStore,
                                        ConsoleScopeGuard scopeGuard,
                                        AuditEventPublisher auditEventPublisher) {
        this.userExportRepository = userExportRepository;
        this.userTagStore = userTagStore;
        this.scopeGuard = scopeGuard;
        this.auditEventPublisher = auditEventPublisher;
    }

    public void export(UserExportQuery query, UserInfo currentUser, OutputStream outputStream)
            throws IOException {
        List<UserExportColumn> columns = columns(query.fields());
        UserExportCriteria criteria = criteria(query, currentUser);
        BufferedWriter writer = new BufferedWriter(
                new OutputStreamWriter(outputStream, StandardCharsets.UTF_8));
        writeRow(writer, columns.stream().map(UserExportColumn::label).toList());
        long[] records = {0};
        if (criteria.orgIds() == null || !criteria.orgIds().isEmpty()) {
            streamRows(criteria, columns, writer, records);
        }
        writer.flush();
        publish(query, currentUser, columns.size(), records[0]);
    }

    private void streamRows(UserExportCriteria criteria, List<UserExportColumn> columns,
                            Writer writer, long[] records) throws IOException {
        try {
            userExportRepository.stream(criteria, columns, values -> {
                try {
                    writeRow(writer, Arrays.asList(values));
                    records[0]++;
                } catch (IOException exception) {
                    throw new UncheckedIOException(exception);
                }
            });
        } catch (UncheckedIOException exception) {
            throw exception.getCause();
        }
    }

    private UserExportCriteria criteria(UserExportQuery query, UserInfo currentUser) {
        if (StringUtils.isNotBlank(query.tagId())
                && userTagStore.findById(query.tagId(), currentUser.getInstId()) == null) {
            throw new NotFoundException("USER_TAG_NOT_FOUND",
                    "User tag was not found: " + query.tagId());
        }
        Set<String> orgIds = scopeGuard.isInstanceAdmin(currentUser)
                ? null : scopeGuard.orgScopes(currentUser);
        if (orgIds != null && StringUtils.isNotBlank(query.orgId())) {
            orgIds = orgIds.contains(query.orgId()) ? Set.of(query.orgId()) : Set.of();
        }
        return new UserExportCriteria(
                currentUser.getInstId(),
                query.id(),
                query.username(),
                query.displayName(),
                query.employeeNumber(),
                query.userType(),
                query.departmentId(),
                query.email(),
                query.mobile(),
                query.orgId(),
                query.status(),
                query.tagId(),
                orgIds);
    }

    private static List<UserExportColumn> columns(String fields) {
        String selected = StringUtils.isBlank(fields) ? DEFAULT_FIELDS : fields;
        List<UserExportColumn> columns = new ArrayList<>();
        for (String field : selected.split(",")) {
            UserExportColumn column = UserExportColumn.byLabel(field);
            if (column == null) {
                throw new ValidationException("USER_EXPORT_FIELD_INVALID",
                        "Unknown export field: " + field.trim());
            }
            if (!columns.contains(column)) {
                columns.add(column);
            }
        }
        return columns;
    }

    private void publish(UserExportQuery query, UserInfo currentUser, int fieldCount,
                         long records) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("records", records);
        payload.put("fields", fieldCount);
        if (query.tagId() != null) {
            payload.put("tagId", query.tagId());
        }
        if (query.orgId() != null) {
            payload.put("orgId", query.orgId());
        }
        if (query.status() != null) {
            payload.put("status", query.status());
        }
        auditEventPublisher.publish(currentUser.getInstId(), null, currentUser.getId(),
                currentUser.getUsername(), EVENT_TYPE, AGGREGATE, currentUser.getId(), payload);
    }

    private static void writeRow(Writer writer, List<String> values) throws IOException {
        for (int index = 0; index < values.size(); index++) {
            if (index > 0) {
                writer.write(',');
            }
            writer.write(escape(values.get(index)));
        }
        writer.write("\r\n");
    }

    private static String escape(String value) {
        if (value == null) {
            return "";
        }
        boolean quoted = value.indexOf(',') >= 0
                || value.indexOf('"') >= 0
                || value.indexOf('\n') >= 0
                || value.indexOf('\r') >= 0;
        if (!quoted) {
            return value;
        }
        return '"' + value.replace("\"", "\"\"") + '"';
    }
}