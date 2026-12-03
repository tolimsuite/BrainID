package cn.tolim.brainid.communal.synchronizer.dingtalk;

import cn.tolim.brainid.communal.core.constant.auth.ConstsStatus;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.synchronizer.entity.SynchroAssociation;
import cn.tolim.brainid.communal.data.synchronizer.entity.SynchroRelated;
import cn.tolim.brainid.communal.synchronizer.core.contract.AbstractSynchronizerService;
import cn.tolim.brainid.communal.synchronizer.core.contract.ISynchronizerService;
import com.dingtalk.api.DefaultDingTalkClient;
import com.dingtalk.api.request.OapiV2UserListRequest;
import com.dingtalk.api.response.OapiV2UserListResponse;
import com.dingtalk.api.response.OapiV2UserListResponse.ListUserResponse;
import com.taobao.api.ApiException;
import org.apache.commons.lang3.StringUtils;
import org.joda.time.DateTime;
import org.joda.time.format.DateTimeFormat;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.lang.reflect.InvocationTargetException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static cn.tolim.brainid.communal.synchronizer.core.support.FieldUtil.*;

@Service
public class DingtalkUsersService extends AbstractSynchronizerService implements ISynchronizerService {
    static final Logger _logger = LoggerFactory.getLogger(DingtalkUsersService.class);
    private static final Integer USER_TYPE = 1;
    public static final String DEFAULT_BASE_URL = "https://oapi.dingtalk.com";
    String baseUrl = DEFAULT_BASE_URL;
    String access_token;

    public DingtalkUsersService() {
    }

    public DingtalkUsersService(String baseUrl) {
        this.baseUrl = baseUrl;
    }

    @Override
    public void sync() {
        _logger.info("Sync Dingtalk Users...");
        try {
            List<SynchroRelated> synchroRelateds =
                    synchroRelatedService.findOrgs(this.synchronizer);

            for (SynchroRelated relatedOrg : synchroRelateds) {
                _logger.debug("DingTalk deptId : {}", relatedOrg.getOriginId());
                List<ListUserResponse> users = requestAllUsers(access_token, relatedOrg.getOriginId());
                if (!users.isEmpty()) {
                    for (ListUserResponse user : users) {
                        _logger.debug("name : {} , {} , {}", user.getName(), user.getLoginId(), user.getUserid());

                        UserInfo userInfo = buildUserInfoByFieldMap(user, relatedOrg);
                        _logger.trace("Synchronizing Dingtalk user {}", userInfo.getUsername());
                        userInfo.setPassword(userInfo.getUsername() + UserInfo.DEFAULT_PASSWORD_SUFFIX);
                        userInfoService.saveOrUpdate(userInfo);

                        SynchroRelated synchroRelated = new SynchroRelated(
                                userInfo.getId(),
                                userInfo.getUsername(),
                                userInfo.getDisplayName(),
                                UserInfo.CLASS_TYPE,
                                synchronizer.getId(),
                                synchronizer.getName(),
                                user.getUnionid(),
                                user.getName(),
                                user.getUserid(),
                                "",
                                synchronizer.getInstId());
                        synchroRelatedService.updateSynchroRelated(
                                this.synchronizer, synchroRelated, UserInfo.CLASS_TYPE);

                        socialsAssociate(synchroRelated, "dingtalk");
                    }
                }
            }

        } catch (Exception e) {
            _logger.error("Failed to synchronize Dingtalk users", e);
            throw new IllegalStateException("Failed to synchronize Dingtalk users", e);
        }

    }

    public OapiV2UserListResponse requestUsers(String accessToken, String deptId, Long cursor) throws ApiException {
        DefaultDingTalkClient client = new DefaultDingTalkClient(baseUrl + "/topapi/v2/user/list");
        client.setNeedEnableLogger(false);
        OapiV2UserListRequest req = new OapiV2UserListRequest();
        req.setDeptId(Long.parseLong(deptId));
        req.setCursor(cursor);
        req.setSize(100L);
        req.setOrderField("modify_desc");
        req.setContainAccessLimit(true);
        req.setLanguage("zh_CN");
        OapiV2UserListResponse response = client.execute(req, accessToken);
        _logger.trace("response : {}", response.getBody());
        return response;
    }

    public List<ListUserResponse> requestAllUsers(String accessToken, String deptId) throws ApiException {
        List<ListUserResponse> users = new ArrayList<>();
        Set<Long> fetchedCursors = new HashSet<>();
        fetchedCursors.add(0L);
        long cursor = 0L;
        while (true) {
            OapiV2UserListResponse response = requestUsers(accessToken, deptId, cursor);
            if (response.getErrcode() == null || response.getErrcode() != 0) {
                _logger.warn("Dingtalk user page request failed for department {} with errcode {} and errmsg {}",
                        deptId, response.getErrcode(), response.getErrmsg());
                return users;
            }
            if (response.getResult() == null) {
                _logger.warn("Dingtalk user page for department {} has no result", deptId);
                return users;
            }
            if (response.getResult().getList() != null) {
                users.addAll(response.getResult().getList());
            }
            if (!Boolean.TRUE.equals(response.getResult().getHasMore())) {
                return users;
            }
            Long nextCursor = response.getResult().getNextCursor();
            if (nextCursor == null || !fetchedCursors.add(nextCursor)) {
                _logger.warn("Dingtalk user cursor {} repeated for department {}; stop pagination",
                        nextCursor, deptId);
                return users;
            }
            cursor = nextCursor;
        }
    }

    public UserInfo buildUserInfo(ListUserResponse user, SynchroRelated relatedOrg) {
        UserInfo userInfo = new UserInfo();

        userInfo.setUsername(user.getUserid());
        userInfo.setNickName(user.getName());
        userInfo.setDisplayName(user.getName());
        userInfo.setFormattedName(user.getName());

        userInfo.setEmail(StringUtils.isBlank(user.getEmail()) ? user.getUserid() + "@tolim.cn" : user.getEmail());
        userInfo.setEntryDate(new DateTime(user.getHiredDate()).toString(DateTimeFormat.forPattern("yyyy-MM-dd")));
        userInfo.setMobile(user.getMobile());

        userInfo.setDepartmentId(relatedOrg.getObjectId() + "");
        userInfo.setDepartment(relatedOrg.getObjectName());
        userInfo.setEmployeeNumber(user.getJobNumber());
        userInfo.setJobTitle(user.getTitle());
        userInfo.setWorkEmail(user.getOrgEmail());
        userInfo.setWorkPhoneNumber(user.getTelephone());
        userInfo.setWorkOfficeName(user.getWorkPlace());
        if (user.getActive()) {
            userInfo.setStatus(ConstsStatus.ACTIVE);
        } else {
            userInfo.setStatus(ConstsStatus.INACTIVE);
        }

        userInfo.setDescription("dingtalk " + user.getRemark());
        return userInfo;
    }

    public UserInfo buildUserInfoByFieldMap(ListUserResponse user, SynchroRelated relatedOrg) {
        UserInfo userInfo = new UserInfo();
        Map<String, String> fieldMap = getFieldMap(Long.parseLong(synchronizer.getId()));
        for (Map.Entry<String, String> entry : fieldMap.entrySet()) {

            String userInfoProperty = entry.getKey();
            String sourceProperty = entry.getValue();

            try {
                Object sourceValue = null;

                if ("email".equals(sourceProperty)) {
                    userInfo.setEmail(StringUtils.isBlank(user.getEmail()) ? user.getUserid() + "@tolim.cn" : user.getEmail());
                    continue;
                }
                if ("active".equals(sourceProperty)) {
                    userInfo.setStatus(user.getActive() ? ConstsStatus.ACTIVE : ConstsStatus.INACTIVE);
                    continue;
                }
                if ("remark".equals(sourceProperty)) {
                    userInfo.setDescription("dingtalk " + user.getRemark());
                    continue;
                }
                if ("hiredDate".equals(sourceProperty)) {
                    userInfo.setEntryDate(new DateTime(user.getHiredDate()).toString(DateTimeFormat.forPattern("yyyy-MM-dd")));
                    continue;
                }
                if (hasField(OapiV2UserListResponse.ListUserResponse.class, sourceProperty)) {
                    sourceValue = getFieldValue(user, sourceProperty);
                } else if (hasField(SynchroRelated.class, sourceProperty)) {
                    sourceValue = getFieldValue(relatedOrg, sourceProperty);
                }

                if (sourceValue != null) {
                    setFieldValue(userInfo, userInfoProperty, sourceValue);
                }

            } catch (NoSuchMethodException | InvocationTargetException | IllegalAccessException e) {
                _logger.error("Failed to map user field '{}' from '{}'", userInfoProperty, sourceProperty, e);
                throw new IllegalStateException(
                        "Failed to map user field '" + userInfoProperty + "' from '" + sourceProperty + "'", e);
            }
        }
        userInfo.setInstId(this.synchronizer.getInstId());
        userInfo.setUserType("EMPLOYEE");
        userInfo.setUserState("RESIDENT");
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

    public void setAccess_token(String access_token) {
        this.access_token = access_token;
    }

    public String getBaseUrl() {
        return baseUrl;
    }

    public void setBaseUrl(String baseUrl) {
        this.baseUrl = baseUrl;
    }

}
