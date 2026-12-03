package cn.tolim.brainid.communal.synchronizer.feishu;

import cn.tolim.brainid.communal.core.constant.auth.ConstsStatus;
import cn.tolim.brainid.communal.core.http.AuthorizationHeaderUtils;
import cn.tolim.brainid.communal.core.http.HttpRequestAdapter;
import cn.tolim.brainid.communal.core.util.codec.JsonUtils;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.synchronizer.entity.SynchroAssociation;
import cn.tolim.brainid.communal.data.synchronizer.entity.SynchroRelated;
import cn.tolim.brainid.communal.synchronizer.core.contract.AbstractSynchronizerService;
import cn.tolim.brainid.communal.synchronizer.core.contract.ISynchronizerService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.lang.reflect.InvocationTargetException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static cn.tolim.brainid.communal.synchronizer.core.support.FieldUtil.*;

@Service
public class FeishuUsersService extends AbstractSynchronizerService implements ISynchronizerService {
    final static Logger _logger = LoggerFactory.getLogger(FeishuUsersService.class);
    private static final Integer USER_TYPE = 1;
    public static final String DEFAULT_BASE_URL = "https://open.feishu.cn";
    private static final String USERS_PATH =
            "/open-apis/contact/v3/users/find_by_department?department_id=%s&page_size=50";
    String baseUrl = DEFAULT_BASE_URL;
    String access_token;

    public FeishuUsersService() {
    }

    public FeishuUsersService(String baseUrl) {
        this.baseUrl = baseUrl;
    }

    @Override
    public void sync() {
        _logger.info("Sync Feishu Users...");
        try {
            List<SynchroRelated> synchroRelateds =
                    synchroRelatedService.findOrgs(this.synchronizer);

            for (SynchroRelated relatedOrg : synchroRelateds) {
                List<FeishuUsers> users = requestAllUsers(access_token, relatedOrg.getOriginId());
                if (!users.isEmpty()) {
                    for (FeishuUsers feiShuUser : users) {
                        UserInfo userInfo = buildUserInfoByFieldMapper(feiShuUser, relatedOrg);
                        _logger.debug("Synchronizing Feishu user {}", userInfo.getUsername());
                        userInfo.setPassword(userInfo.getUsername() + UserInfo.DEFAULT_PASSWORD_SUFFIX);
                        userInfoService.saveOrUpdate(userInfo);

                        SynchroRelated synchroRelated = new SynchroRelated(
                                userInfo.getId(),
                                userInfo.getUsername(),
                                userInfo.getDisplayName(),
                                UserInfo.CLASS_TYPE,
                                synchronizer.getId(),
                                synchronizer.getName(),
                                feiShuUser.getOpen_id(),
                                feiShuUser.getName(),
                                feiShuUser.getUser_id(),
                                feiShuUser.getUnion_id(),
                                synchronizer.getInstId());
                        synchroRelatedService.updateSynchroRelated(
                                this.synchronizer, synchroRelated, UserInfo.CLASS_TYPE);

                        synchroRelated.setOriginId(feiShuUser.getUnion_id());
                        socialsAssociate(synchroRelated, "feishu");

                    }
                }
            }

        } catch (Exception e) {
            _logger.error("Failed to synchronize Feishu users", e);
            throw new IllegalStateException("Failed to synchronize Feishu users", e);
        }

    }

    public FeishuUsersResponse requestUsers(String accessToken, String deptId, String pageToken) {
        HttpRequestAdapter request = new HttpRequestAdapter();
        HashMap<String, String> headers = new HashMap<String, String>();
        headers.put("Authorization", AuthorizationHeaderUtils.createBearer(accessToken));
        String url = String.format(baseUrl + USERS_PATH, deptId);
        if (pageToken != null && !pageToken.isBlank()) {
            url = url + "&page_token=" + URLEncoder.encode(pageToken, StandardCharsets.UTF_8);
        }
        String responseBody = request.get(url, headers);
        _logger.trace("response : " + responseBody);
        return JsonUtils.stringToObject(responseBody, FeishuUsersResponse.class);
    }

    public List<FeishuUsers> requestAllUsers(String accessToken, String deptId) {
        List<FeishuUsers> users = new ArrayList<>();
        Set<String> fetchedPageTokens = new HashSet<>();
        String pageToken = null;
        while (true) {
            FeishuUsersResponse response = requestUsers(accessToken, deptId, pageToken);
            if (response.getCode() != 0) {
                _logger.warn("Feishu user page request failed for department {} with code {} and message {}",
                        deptId, response.getCode(), response.getMessage());
                return users;
            }
            FeishuUsersData data = response.getData();
            if (data == null) {
                _logger.warn("Feishu user page for department {} has no data", deptId);
                return users;
            }
            if (data.getItems() != null) {
                users.addAll(data.getItems());
            }
            if (!data.isHas_more()) {
                return users;
            }
            String nextPageToken = data.getPage_token();
            if (nextPageToken == null || nextPageToken.isBlank()) {
                _logger.warn("Feishu user page for department {} reports has_more without a page token", deptId);
                return users;
            }
            if (!fetchedPageTokens.add(nextPageToken)) {
                _logger.warn("Feishu user page token {} repeated for department {}; stop pagination",
                        nextPageToken, deptId);
                return users;
            }
            pageToken = nextPageToken;
        }
    }

    public void postSync(UserInfo userInfo) {

    }

    public UserInfo buildUserInfo(FeishuUsers user, SynchroRelated relatedOrg) {
        UserInfo userInfo = new UserInfo();
        userInfo.setId(userInfo.generateId());
        userInfo.setUsername(user.getUser_id());
        userInfo.setNickName(user.getNickname());
        userInfo.setDisplayName(user.getName());

        userInfo.setMobile(user.getMobile());
        userInfo.setEmail(user.getEmail());
        userInfo.setGender(user.getGender());

        userInfo.setEmployeeNumber(user.getEmployee_no());
        userInfo.setWorkPhoneNumber(user.getMobile());

        userInfo.setDepartmentId(relatedOrg.getObjectId());
        userInfo.setDepartment(relatedOrg.getObjectName());

        userInfo.setJobTitle(user.getJob_title());
        userInfo.setWorkAddressFormatted(user.getWork_station());

        if (user.getStatus() != null && user.getStatus().isIs_activated()) {
            userInfo.setStatus(ConstsStatus.ACTIVE);
        } else {
            userInfo.setStatus(ConstsStatus.INACTIVE);
        }
        userInfo.setInstId(this.synchronizer.getInstId());
        return userInfo;
    }

    public UserInfo buildUserInfoByFieldMapper(FeishuUsers user, SynchroRelated relatedOrg) {
        UserInfo userInfo = new UserInfo();
        Map<String, String> fieldMap = this.getFiledMap(Long.parseLong(synchronizer.getId()));
        for (Map.Entry<String, String> entry : fieldMap.entrySet()) {

            String userInfoProperty = entry.getKey();
            String sourceProperty = entry.getValue();

            try {
                Object sourceValue = null;
                if ("status".equals(sourceProperty)) {
                    if (user.getStatus().isIs_activated()) {
                        setFieldValue(userInfo, "status", ConstsStatus.ACTIVE);
                    } else {
                        setFieldValue(userInfo, "status", ConstsStatus.INACTIVE);
                    }
                    continue;
                }
                if (hasField(user.getClass(), sourceProperty)) {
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
        // These attributes are handled specially and must not be persisted as field mappings.
        try {
            if (userInfo.getUsername() == null) {
                userInfo.setUsername(user.getOpen_id());
            }
            setFieldValue(userInfo, "id", userInfo.generateId());
            setFieldValue(userInfo, "instId", this.synchronizer.getInstId());
            userInfo.setUserType("EMPLOYEE");
            userInfo.setUserState("RESIDENT");
        } catch (NoSuchMethodException | InvocationTargetException | IllegalAccessException e) {
            _logger.error("Failed to apply fixed Feishu user attributes", e);
            throw new IllegalStateException("Failed to apply fixed Feishu user attributes", e);
        }
        return userInfo;
    }

    public Map<String, String> getFiledMap(Long jobId) {
        Map<String, String> fieldMap = new HashMap<>();
        List<SynchroAssociation> syncJobConfigFieldList = synchroAssociationService.findBySyncId(jobId);
        for (SynchroAssociation element : syncJobConfigFieldList) {
            if (Integer.parseInt(element.getObjectType()) == USER_TYPE.intValue()) {
                fieldMap.put(element.getTargetField(), element.getSourceField());
            }
        }
        return fieldMap;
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
