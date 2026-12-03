package cn.tolim.brainid.communal.synchronizer.workweixin;

import cn.tolim.brainid.communal.core.constant.auth.ConstsStatus;
import cn.tolim.brainid.communal.core.http.HttpRequestAdapter;
import cn.tolim.brainid.communal.core.util.codec.JsonUtils;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.synchronizer.entity.SynchroAssociation;
import cn.tolim.brainid.communal.data.synchronizer.entity.SynchroRelated;
import cn.tolim.brainid.communal.synchronizer.core.contract.AbstractSynchronizerService;
import cn.tolim.brainid.communal.synchronizer.core.contract.ISynchronizerService;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.lang.reflect.InvocationTargetException;
import java.sql.Types;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static cn.tolim.brainid.communal.synchronizer.core.support.FieldUtil.*;

@Service
public class WorkweixinUsersService extends AbstractSynchronizerService implements ISynchronizerService {
    final static Logger _logger = LoggerFactory.getLogger(WorkweixinUsersService.class);

    private static final Integer USER_TYPE = 1;
    public static final String DEFAULT_BASE_URL = "https://qyapi.weixin.qq.com";
    private static final String USERS_PATH =
            "/cgi-bin/user/list?access_token=%s&department_id=%s&fetch_child=0";
    String baseUrl = DEFAULT_BASE_URL;
    String access_token;

    public WorkweixinUsersService() {
    }

    public WorkweixinUsersService(String baseUrl) {
        this.baseUrl = baseUrl;
    }

    private static void updateExistingUserInfo(Map<String, String> fieldMap, UserInfo brainidUserNew, UserInfo existingUser) {
        fieldMap.keySet().forEach(fieldName -> {
            if (!StringUtils.equalsAny(fieldName, "id", "password", "instId", "userType")) {
                try {
                    Object newValue = getFieldValue(brainidUserNew, fieldName);
                    setFieldValue(existingUser, fieldName, newValue);
                } catch (NoSuchMethodException | InvocationTargetException |
                         IllegalAccessException e) {
                    _logger.error("update existingUser error: fieldName: {}, error: {}", fieldName, e.getMessage());
                }
            }
        });
        existingUser.setDepartmentId(brainidUserNew.getDepartmentId());
        existingUser.setDepartment(brainidUserNew.getDepartment());
    }

    @Override
    public void sync() {
        _logger.info("Sync Workweixin Users...");
        try {
            List<SynchroRelated> synchroRelatedOrgList = synchroRelatedService.findOrgs(this.synchronizer);
            Map<String, SynchroRelated> userRelationHistoryMap = loadUserRelationHistory();

            Map<String, String> fieldMap = getFieldMap(Long.parseLong(synchronizer.getId()));
            String wxUserIdInBrainIDField = getWxUserMappingField(fieldMap, "userid");

            boolean fetchFailed = false;
            for (SynchroRelated relatedOrg : synchroRelatedOrgList) {
                WorkWeixinUsersResponse usersResponse =
                        requestUsers(access_token, relatedOrg.getOriginId());

                if (usersResponse == null || usersResponse.getErrcode() != 0 || usersResponse.getUserlist() == null) {
                    fetchFailed = true;
                    _logger.warn("[同步微信用户] 拉取部门 {} (originId={}) 用户失败, errcode={}, errmsg={}",
                            relatedOrg.getObjectName(), relatedOrg.getOriginId(),
                            usersResponse == null ? "null" : usersResponse.getErrcode(),
                            usersResponse == null ? "null" : usersResponse.getErrmsg());
                    continue;
                }

                for (WorkWeixinUsers wxUser : usersResponse.getUserlist()) {
                    userRelationHistoryMap.remove(wxUser.getUserid());
                    UserInfo brainidUserNew = buildUserInfoByFiledMap(wxUser, fieldMap);

                    // Use the primary department because a WeCom user can belong to several departments.
                    String mainDepartment = String.valueOf(wxUser.getMain_department());
                    synchroRelatedOrgList.stream().filter(syncInfo -> StringUtils.equals(syncInfo.getOriginId(), mainDepartment))
                            .findFirst()
                            .ifPresent(orgRelInfo -> {
                                brainidUserNew.setDepartmentId(orgRelInfo.getObjectId());
                                brainidUserNew.setDepartment(orgRelInfo.getObjectName());
                            });

                    UserInfo existingUser = getUserByWxUserIdMappingField(wxUserIdInBrainIDField, wxUser.getUserid());
                    SynchroRelated userSyncRecord = synchroRelatedService.findByOriginId(synchronizer, wxUser.getUserid(), UserInfo.CLASS_TYPE);

                    if (userSyncRecord != null) {
                        if (existingUser != null) {
                            _logger.info("[同步微信用户] 用户 {} {} 已存在, 进行信息更新", wxUser.getUserid(), wxUser.getName());
                            updateExistingUserInfo(fieldMap, brainidUserNew, existingUser);
                            userInfoService.update(existingUser);
                            continue;

                        } else {
                            _logger.info("[同步微信用户] 用户 {} {} 被删除了, 重新创建用户", wxUser.getUserid(), wxUser.getName());
                            brainidUserNew.setId(userSyncRecord.getObjectId());
                        }
                    } else {
                        // A missing synchronization record does not prove the user is absent; check manually created users.
                        if (existingUser != null) {
                            _logger.warn("[同步微信用户] 用户 {} {} 无法确认和本地的用户是否是同一人 跳过同步", wxUser.getUserid(), wxUser.getName());
                            // Do not link a manually created user because identity with the WeCom user cannot be confirmed.
                            continue;
                        }
                        _logger.info("[同步微信用户] 用户 {} {} 不存在, 正常创建用户", wxUser.getUserid(), wxUser.getName());
                        brainidUserNew.setId(brainidUserNew.generateId());

                    }

                    _logger.debug("Synchronizing Workweixin user {}", brainidUserNew.getUsername());
                    brainidUserNew.setPassword(brainidUserNew.getUsername() + UserInfo.DEFAULT_PASSWORD_SUFFIX);
                    // Keep username unique per institution; username is the duplicate-check field.
                    userInfoService.saveOrUpdate(brainidUserNew);

                    SynchroRelated synchroRelated = new SynchroRelated(
                            brainidUserNew.getId(),
                            brainidUserNew.getUsername(),
                            brainidUserNew.getDisplayName(),
                            UserInfo.CLASS_TYPE,
                            synchronizer.getId(),
                            synchronizer.getName(),
                            wxUser.getUserid(),
                            wxUser.getName(),
                            wxUser.getUserid(),
                            "",
                            synchronizer.getInstId());

                    synchroRelatedService.updateSynchroRelated(
                            this.synchronizer, synchroRelated, UserInfo.CLASS_TYPE);

                    socialsAssociate(synchroRelated, "workweixin");
                }
            }

            if (fetchFailed) {
                _logger.warn("[同步微信用户] 存在部门用户拉取失败，跳过缺失用户禁用流程。");
                return;
            }

            disableMissingUsers(userRelationHistoryMap);
        } catch (Exception e) {
            _logger.error("[同步微信用户] 同步用户失败", e);
        }

    }

    public WorkWeixinUsersResponse requestUsers(String accessToken, String deptId) {
        HttpRequestAdapter request = new HttpRequestAdapter();
        String responseBody = request.get(String.format(baseUrl + USERS_PATH, accessToken, deptId));
        _logger.trace("response : {}", responseBody);
        return JsonUtils.stringToObject(responseBody, WorkWeixinUsersResponse.class);
    }

    public void postSync(UserInfo userInfo) {

    }

    public UserInfo buildUserInfo(WorkWeixinUsers user) {
        UserInfo userInfo = new UserInfo();
        userInfo.setUsername(user.getUserid());
        userInfo.setNickName(user.getAlias());
        userInfo.setDisplayName(user.getName());

        userInfo.setMobile(user.getMobile());
        userInfo.setEmail(user.getEmail());
        userInfo.setGender(Integer.parseInt(user.getGender()));

        userInfo.setWorkPhoneNumber(user.getTelephone());
        userInfo.setDepartmentId(user.getMain_department() + "");
        userInfo.setJobTitle(user.getPosition());
        userInfo.setWorkAddressFormatted(user.getAddress());

        if (user.getStatus() == 1) {
            userInfo.setStatus(ConstsStatus.ACTIVE);
        } else {
            userInfo.setStatus(ConstsStatus.INACTIVE);
        }
        userInfo.setInstId(this.synchronizer.getInstId());
        return userInfo;
    }

    public UserInfo buildUserInfoByFiledMap(WorkWeixinUsers user, Map<String, String> fieldMap) {
        UserInfo userInfo = new UserInfo();
        for (Map.Entry<String, String> entry : fieldMap.entrySet()) {

            String userInfoProperty = entry.getKey();
            String sourceProperty = entry.getValue();

            try {
                Object sourceValue = null;
                if ("status".equals(sourceProperty)) {
                    userInfo.setStatus(user.getStatus() == 1 ? ConstsStatus.ACTIVE : ConstsStatus.INACTIVE);
                    continue;
                }
                if (hasField(user.getClass(), sourceProperty)) {
                    sourceValue = getFieldValue(user, sourceProperty);
                }
                if (sourceValue != null) {
                    setFieldValue(userInfo, userInfoProperty, sourceValue);
                }

            } catch (NoSuchMethodException | InvocationTargetException | IllegalAccessException e) {
                _logger.error("buildUserInfoByFiledMap error: sourceProperty: {}, error: {}", sourceProperty, e.getMessage());
            }
        }

        userInfo.setUserType("EMPLOYEE");
        userInfo.setUserState("RESIDENT");
        userInfo.setInstId(this.synchronizer.getInstId());
        return userInfo;
    }

    public Map<String, String> getFieldMap(Long jobId) {
        Map<String, String> userFieldMap = new HashMap<>();
        List<SynchroAssociation> syncJobConfigFieldList = synchroAssociationService.findBySyncId(jobId);
        for (SynchroAssociation element : syncJobConfigFieldList) {
            if (Integer.parseInt(element.getObjectType()) == USER_TYPE.intValue()) {
                userFieldMap.put(element.getTargetField(), element.getSourceField());
            }
        }
        return userFieldMap;
    }

    public String getWxUserMappingField(Map<String, String> fieldMap, String wxField) {
        for (Map.Entry<String, String> entry : fieldMap.entrySet()) {
            String userInfoProperty = entry.getKey();
            String sourceProperty = entry.getValue();
            if (sourceProperty.equals(wxField)) {
                return userInfoProperty;
            }
        }
        throw new RuntimeException(String.format("未找到企业微信字段'%s'映射后的本地字段，请检查同步器(ID: %s)的字段映射配置", wxField, this.synchronizer.getId()));
    }

    public UserInfo getUserByWxUserIdMappingField(String fieldName, String fieldValue) {
        return userInfoService.findOne(fieldName + " = ? and instId = ?",
                new Object[]{fieldValue, this.synchronizer.getInstId()},
                new int[]{Types.VARCHAR, Types.VARCHAR}
        );
    }

    public void setAccess_token(String access_token) {
        this.access_token = access_token;
    }

    public String getBaseUrl() {
        return baseUrl;
    }

    public void setBaseUrl(String baseUrl) {
        this.baseUrl = baseUrl;
    }

    private Map<String, SynchroRelated> loadUserRelationHistory() {
        Map<String, SynchroRelated> _userRelationHistoryMap = new HashMap<>();
        List<SynchroRelated> historyRecords = synchroRelatedService.find(
                "instid = ? and syncId = ? and objecttype = ?",
                new Object[]{synchronizer.getInstId(), synchronizer.getId(), UserInfo.CLASS_TYPE},
                new int[]{Types.VARCHAR, Types.VARCHAR, Types.VARCHAR}
        );
        if (historyRecords != null) {
            for (SynchroRelated related : historyRecords) {
                _userRelationHistoryMap.put(related.getOriginId(), related);
            }
        }
        return _userRelationHistoryMap;
    }

    private void disableMissingUsers(Map<String, SynchroRelated> _userRelationHistoryMap) {
        if (_userRelationHistoryMap.isEmpty()) {
            _logger.info("[同步微信用户] 本次同步未发现需要禁用的历史用户。");
            return;
        }
        _logger.info("[同步微信用户] 发现 {} 个历史同步用户未出现在本次企业微信返回，开始禁用。", _userRelationHistoryMap.size());
        for (SynchroRelated orphanRelation : _userRelationHistoryMap.values()) {
            UserInfo localUser = userInfoService.get(orphanRelation.getObjectId());
            if (localUser == null) {
                _logger.warn("[同步微信用户] 历史同步用户 originId={} (objectId={}) 在本地不存在，跳过禁用。", orphanRelation.getOriginId(), orphanRelation.getObjectId());
                continue;
            }
            if (localUser.getStatus() == ConstsStatus.DISABLED && "WITHDRAWN".equals(localUser.getUserState())) {
                _logger.debug("[同步微信用户] 用户 {} (originId={}) 已处于禁用且离职状态，跳过更新。", localUser.getUsername(), orphanRelation.getOriginId());
                continue;
            }
            localUser.setStatus(ConstsStatus.DISABLED);
            localUser.setUserState("WITHDRAWN");
            userInfoService.update(localUser);
            _logger.info("[同步微信用户] 用户 {} (originId={}) 已标记为禁用，userState=WITHDRAWN。", localUser.getUsername(), orphanRelation.getOriginId());
        }
    }
}
