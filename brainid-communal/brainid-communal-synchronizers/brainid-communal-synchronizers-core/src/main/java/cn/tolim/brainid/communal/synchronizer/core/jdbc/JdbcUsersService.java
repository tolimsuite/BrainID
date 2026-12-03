package cn.tolim.brainid.communal.synchronizer.core.jdbc;

import cn.tolim.brainid.communal.core.constant.auth.ConstsStatus;
import cn.tolim.brainid.communal.data.common.entity.DbTableMetaData;
import cn.tolim.brainid.communal.data.common.support.JdbcMetadataReader;
import cn.tolim.brainid.communal.data.common.support.JdbcUtils;
import cn.tolim.brainid.communal.data.history.entity.HistorySynchronizer;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.synchronizer.entity.SynchroAssociation;
import cn.tolim.brainid.communal.synchronizer.core.contract.AbstractSynchronizerService;
import cn.tolim.brainid.communal.synchronizer.core.contract.ISynchronizerService;
import org.apache.commons.beanutils.PropertyUtils;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.lang.reflect.InvocationTargetException;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static cn.tolim.brainid.communal.synchronizer.core.support.FieldUtil.setFieldValue;

@Service
public class JdbcUsersService extends AbstractSynchronizerService implements ISynchronizerService {
    static final Logger _logger = LoggerFactory.getLogger(JdbcUsersService.class);

    private static final Integer USER_TYPE = 1;
    static ArrayList<ColumnFieldMapper> mapperList = new ArrayList<>();

    static {
        mapperList.add(new ColumnFieldMapper("id", "id", "String"));
        mapperList.add(new ColumnFieldMapper("username", "username", "String"));
        mapperList.add(new ColumnFieldMapper("picture", "picture", "String"));
        mapperList.add(new ColumnFieldMapper("displayname", "displayName", "String"));
        mapperList.add(new ColumnFieldMapper("nickname", "nickName", "String"));
        mapperList.add(new ColumnFieldMapper("mobile", "mobile", "String"));
        mapperList.add(new ColumnFieldMapper("email", "email", "String"));
        mapperList.add(new ColumnFieldMapper("birthdate", "birthDate", "String"));
        mapperList.add(new ColumnFieldMapper("usertype", "userType", "String"));
        mapperList.add(new ColumnFieldMapper("userstate", "userState", "String"));
        mapperList.add(new ColumnFieldMapper("windowsaccount", "windowsAccount", "String"));
        mapperList.add(new ColumnFieldMapper("givenname", "givenName", "String"));
        mapperList.add(new ColumnFieldMapper("middlename", "middleName", "String"));
        mapperList.add(new ColumnFieldMapper("married", "married", "Int"));
        mapperList.add(new ColumnFieldMapper("gender", "gender", "Int"));
        mapperList.add(new ColumnFieldMapper("idtype", "idType", "Int"));
        mapperList.add(new ColumnFieldMapper("idcardno", "idCardNo", "String"));
        mapperList.add(new ColumnFieldMapper("website", "webSite", "String"));
        mapperList.add(new ColumnFieldMapper("startworkdate", "startWorkDate", "String"));
        mapperList.add(new ColumnFieldMapper("workcountry", "workCountry", "String"));
        mapperList.add(new ColumnFieldMapper("workregion", "workRegion", "String"));
        mapperList.add(new ColumnFieldMapper("worklocality", "workLocality", "String"));
        mapperList.add(new ColumnFieldMapper("workstreetaddress", "workStreetAddress", "String"));
        mapperList.add(new ColumnFieldMapper("workaddressformatted", "workAddressFormatted", "String"));
        mapperList.add(new ColumnFieldMapper("workemail", "workEmail", "String"));
        mapperList.add(new ColumnFieldMapper("workphonenumber", "workPhoneNumber", "String"));
        mapperList.add(new ColumnFieldMapper("workpostalcode", "workPostalCode", "String"));
        mapperList.add(new ColumnFieldMapper("workfax", "workFax", "String"));
        mapperList.add(new ColumnFieldMapper("workofficename", "workOfficeName", "String"));
        mapperList.add(new ColumnFieldMapper("homecountry", "homeCountry", "String"));
        mapperList.add(new ColumnFieldMapper("homeregion", "homeRegion", "String"));
        mapperList.add(new ColumnFieldMapper("homelocality", "homeLocality", "String"));
        mapperList.add(new ColumnFieldMapper("homestreetaddress", "homeStreetAddress", "String"));
        mapperList.add(new ColumnFieldMapper("homeaddressformatted", "homeAddressFormatted", "String"));
        mapperList.add(new ColumnFieldMapper("homeemail", "homeEmail", "String"));
        mapperList.add(new ColumnFieldMapper("homephoneNumber", "homePhonenumber", "String"));
        mapperList.add(new ColumnFieldMapper("homepostalcode", "homePostalCode", "String"));
        mapperList.add(new ColumnFieldMapper("homefax", "homeFax", "String"));
        mapperList.add(new ColumnFieldMapper("employeenumber", "employeeNumber", "String"));
        mapperList.add(new ColumnFieldMapper("costcenter", "costCenter", "String"));
        mapperList.add(new ColumnFieldMapper("organization", "organization", "String"));
        mapperList.add(new ColumnFieldMapper("division", "division", "String"));
        mapperList.add(new ColumnFieldMapper("departmentid", "departmentId", "String"));
        mapperList.add(new ColumnFieldMapper("department", "department", "String"));
        mapperList.add(new ColumnFieldMapper("jobtitle", "jobTitle", "String"));
        mapperList.add(new ColumnFieldMapper("joblevel", "jobLevel", "String"));
        mapperList.add(new ColumnFieldMapper("managerid", "managerId", "String"));
        mapperList.add(new ColumnFieldMapper("manager", "manager", "String"));
        mapperList.add(new ColumnFieldMapper("assistantid", "assistantId", "String"));
        mapperList.add(new ColumnFieldMapper("assistant", "assistant", "String"));
        mapperList.add(new ColumnFieldMapper("entryDate", "entrydate", "String"));
        mapperList.add(new ColumnFieldMapper("quitDate", "quitdate", "String"));
        mapperList.add(new ColumnFieldMapper("ldapdn", "ldapDn", "String"));

        mapperList.add(new ColumnFieldMapper("description", "description", "String"));
        mapperList.add(new ColumnFieldMapper("status", "status", "String"));
    }

    @Override
    public void sync() {
        _logger.info("Sync Jdbc Users...");
        Connection conn = null;
        Statement stmt = null;
        ResultSet rs = null;

        try {
            if (StringUtils.isNotBlank(synchronizer.getUserFilters())) {
                _logger.info("Sync User Filters {}", synchronizer.getUserFilters());
                conn = JdbcUtils.connect(
                        synchronizer.getProviderUrl(),
                        synchronizer.getPrincipal(),
                        synchronizer.getCredentials(),
                        synchronizer.getDriverClass());

                stmt = conn.createStatement();
                rs = stmt.executeQuery(synchronizer.getUserFilters());
                long insertCount = 0;
                long updateCount = 0;
                long readCount = 0;
                while (rs.next()) {
                    UserInfo user = buildUserInfo(rs);
                    UserInfo queryUser = userInfoService.findByUsername(user.getUsername());
                    readCount++;
                    if (queryUser == null) {
                        if (user.getPassword().indexOf("{") > -1 && user.getPassword().indexOf("}") > -1) {
                            userInfoService.insert(user, false);
                        } else {
                            userInfoService.insert(user, true);
                        }
                        user.setBadPasswordCount(1);
                        insertCount++;
                    } else {
                        user.setPassword(null);
                        userInfoService.update(user);
                        updateCount++;
                    }
                    _logger.trace("read Count {} , insert Count {} , updateCount {} ", readCount, insertCount, updateCount);
                }
                _logger.info("read Count {} , insert Count {} , updateCount {} ", readCount, insertCount, updateCount);
            }
        } catch (Exception e) {
            _logger.error("Exception ", e);
        } finally {
            JdbcUtils.release(conn, stmt, rs);
        }
    }

    public UserInfo buildUserInfo(ResultSet rs) throws SQLException {
        DbTableMetaData meta = JdbcMetadataReader.read(rs);
        UserInfo user = new UserInfo();
        for (ColumnFieldMapper mapper : mapperList) {
            if (meta.getColumnsMap().containsKey(mapper.getColumn())) {
                Object value = null;
                if ("String".equalsIgnoreCase(mapper.getType())) {
                    value = rs.getString(mapper.getColumn());
                } else {
                    value = rs.getInt(mapper.getColumn());
                }
                if (value != null) {
                    try {
                        PropertyUtils.setSimpleProperty(user, mapper.getField(), value);
                    } catch (Exception e) {
                        _logger.error("setSimpleProperty ", e);
                    }
                }
            }
        }

        if (meta.getColumnsMap().containsKey("status")) {
            user.setStatus(rs.getInt("status"));
        } else {
            user.setStatus(ConstsStatus.ACTIVE);
        }
        user.setInstId(synchronizer.getInstId());

        if (meta.getColumnsMap().containsKey("password")) {
            user.setPassword(rs.getString("password"));
        } else {
            String last4Char = "6666";
            if (StringUtils.isNotBlank(user.getIdCardNo())) {
                last4Char = user.getIdCardNo().substring(user.getIdCardNo().length() - 4);
            } else if (StringUtils.isNotBlank(user.getMobile())) {
                last4Char = user.getMobile().substring(user.getMobile().length() - 4);
            } else if (StringUtils.isNotBlank(user.getEmployeeNumber())) {
                last4Char = user.getEmployeeNumber().substring(user.getEmployeeNumber().length() - 4);
            }
            user.setPassword(user.getUsername() + "@M" + last4Char);
        }

        HistorySynchronizer historySynchronizer = new HistorySynchronizer();
        historySynchronizer.setId(historySynchronizer.generateId());
        historySynchronizer.setSyncId(synchronizer.getId());
        historySynchronizer.setSyncName(synchronizer.getName());
        historySynchronizer.setObjectId(user.getId());
        historySynchronizer.setObjectName(user.getUsername());
        historySynchronizer.setObjectType(UserInfo.class.getSimpleName());
        historySynchronizer.setInstId(synchronizer.getInstId());
        historySynchronizer.setResult("success");
        historySynchronizerService.insert(historySynchronizer);
        _logger.debug("User {} ", user);

        return user;
    }

    public UserInfo buildUserInfoByFieldMap(ResultSet rs) throws SQLException, InvocationTargetException, NoSuchMethodException, IllegalAccessException {
        DbTableMetaData meta = JdbcMetadataReader.read(rs);
        UserInfo user = new UserInfo();
        Map<String, String> fieldMap = getFieldMap(Long.parseLong(synchronizer.getId()));
        for (Map.Entry<String, String> entry : fieldMap.entrySet()) {

            String column = entry.getValue();
            String field = entry.getKey();
            Object value = null;
            if (meta.getColumnsMap().containsKey(column) && !"status".equals(field) && !"password".equals(field)) {
                value = rs.getObject(column);
                if (value != null) {
                    setFieldValue(user, field, value);
                }
            }

        }
        user.setUserType("EMPLOYEE");
        user.setUserState("RESIDENT");
        // Map other user attributes before the password because password lookup depends on them.
        if (meta.getColumnsMap().containsKey("status")) {
            user.setStatus(rs.getInt("status"));
        } else {
            user.setStatus(ConstsStatus.ACTIVE);
        }
        user.setInstId(synchronizer.getInstId());
        if (meta.getColumnsMap().containsKey("password")) {
            user.setPassword(rs.getString("password"));
        } else {
            String last4Char = "6666";
            if (StringUtils.isNotBlank(user.getIdCardNo())) {
                last4Char = user.getIdCardNo().substring(user.getIdCardNo().length() - 4);
            } else if (StringUtils.isNotBlank(user.getMobile())) {
                last4Char = user.getMobile().substring(user.getMobile().length() - 4);
            } else if (StringUtils.isNotBlank(user.getEmployeeNumber())) {
                last4Char = user.getEmployeeNumber().substring(user.getEmployeeNumber().length() - 4);
            }
            user.setPassword(user.getUsername() + "@M" + last4Char);
        }

        HistorySynchronizer historySynchronizer = new HistorySynchronizer();
        historySynchronizer.setId(historySynchronizer.generateId());
        historySynchronizer.setSyncId(synchronizer.getId());
        historySynchronizer.setSyncName(synchronizer.getName());
        historySynchronizer.setObjectId(user.getId());
        historySynchronizer.setObjectName(user.getUsername());
        historySynchronizer.setObjectType(UserInfo.class.getSimpleName());
        historySynchronizer.setInstId(synchronizer.getInstId());
        historySynchronizer.setResult("success");
        historySynchronizerService.insert(historySynchronizer);
        _logger.debug("User {} ", user);

        return user;
    }

    public Map<String, String> getFieldMap(Long jobId) {
        Map<String, String> fieldMap = new HashMap<>();
        List<SynchroAssociation> syncJobConfigFieldList = synchroAssociationService.findBySyncId(jobId);
        for (SynchroAssociation element : syncJobConfigFieldList) {
            if (Integer.parseInt(element.getObjectType()) == USER_TYPE.intValue()) {
                fieldMap.put(element.getTargetField(), element.getSourceField());
            }
        }
        return fieldMap;
    }
}
