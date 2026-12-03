package cn.tolim.brainid.communal.synchronizer.feishu;

import cn.tolim.brainid.communal.core.constant.auth.ConstsStatus;
import cn.tolim.brainid.communal.core.http.AuthorizationHeaderUtils;
import cn.tolim.brainid.communal.core.http.HttpRequestAdapter;
import cn.tolim.brainid.communal.core.util.codec.JsonUtils;
import cn.tolim.brainid.communal.data.idm.entity.Organizations;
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
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.concurrent.LinkedBlockingQueue;

import static cn.tolim.brainid.communal.synchronizer.core.support.FieldUtil.*;

@Service
public class FeishuOrganizationService extends AbstractSynchronizerService implements ISynchronizerService {
    static final Logger _logger = LoggerFactory.getLogger(FeishuOrganizationService.class);
    private static final Integer ORG_TYPE = 2;
    public static final String DEFAULT_BASE_URL = "https://open.feishu.cn";
    private static final String DEPTS_PATH = "/open-apis/contact/v3/departments/%s/children?page_size=50";
    private static final String ROOT_DEPT_PATH = "/open-apis/contact/v3/departments/%s";
    static String ROOT_DEPT_ID = "0";
    String baseUrl = DEFAULT_BASE_URL;
    String access_token;

    public FeishuOrganizationService() {
    }

    public FeishuOrganizationService(String baseUrl) {
        this.baseUrl = baseUrl;
    }

    @Override
    public void sync() {
        _logger.info("Sync Feishu Organizations ...");

        LinkedBlockingQueue<String> deptsQueue = new LinkedBlockingQueue<String>();

        deptsQueue.add(ROOT_DEPT_ID);
        FeishuDeptsResponse rspRoot = requestDepartment(access_token, ROOT_DEPT_ID);
        Organizations rootOrganization = organizationsService.get(Organizations.ROOT_ORG_ID);
        SynchroRelated rootSynchroRelated = buildSynchroRelated(rootOrganization, rspRoot.getData().getDepartment());

        synchroRelatedService.updateSynchroRelated(
                this.synchronizer, rootSynchroRelated, Organizations.CLASS_TYPE);

        try {
            while (deptsQueue.element() != null) {
                List<FeishuDepts> depts = requestAllChildDepartments(access_token, deptsQueue.poll());
                if (!depts.isEmpty()) {
                    for (FeishuDepts dept : depts) {
                        _logger.debug("dept : id {} , Parent {} , Name {} , od {}",
                                dept.getDepartment_id(),
                                dept.getParent_department_id(),
                                dept.getName(),
                                dept.getOpen_department_id()
                        );
                        deptsQueue.add(dept.getOpen_department_id());
                        SynchroRelated synchroRelated =
                                synchroRelatedService.findByOriginId(
                                        this.synchronizer, dept.getOpen_department_id(), Organizations.CLASS_TYPE);
                        SynchroRelated synchroRelatedParent =
                                synchroRelatedService.findByOriginId(
                                        this.synchronizer, dept.getParent_department_id(), Organizations.CLASS_TYPE);
                        Organizations organization = buildOrganizationByFieldMap(dept, synchroRelatedParent);
                        if (synchroRelated == null) {
                            organization.setId(organization.generateId());
                            organizationsService.insert(organization);
                            _logger.debug("Organizations : " + organization);
                            synchroRelated = buildSynchroRelated(organization, dept);

                        } else {
                            organization.setId(synchroRelated.getObjectId());
                            organizationsService.update(organization);
                        }

                        synchroRelatedService.updateSynchroRelated(
                                this.synchronizer, synchroRelated, Organizations.CLASS_TYPE);
                    }
                }
            }
        } catch (NoSuchElementException e) {
            _logger.debug("Sync Department successful .");
        }

    }

    public FeishuDeptsResponse requestDepartmentList(String access_token, String deptId) {
        return requestDepartmentList(access_token, deptId, null);
    }

    public FeishuDeptsResponse requestDepartmentList(String access_token, String deptId, String pageToken) {
        HttpRequestAdapter request = new HttpRequestAdapter();
        HashMap<String, String> headers = new HashMap<String, String>();
        headers.put("Authorization", AuthorizationHeaderUtils.createBearer(access_token));
        String url = String.format(baseUrl + DEPTS_PATH, deptId);
        if (pageToken != null && !pageToken.isBlank()) {
            url = url + "&page_token=" + URLEncoder.encode(pageToken, StandardCharsets.UTF_8);
        }
        String responseBody = request.get(url, headers);
        _logger.trace("response : " + responseBody);
        return JsonUtils.stringToObject(responseBody, FeishuDeptsResponse.class);
    }

    public List<FeishuDepts> requestAllChildDepartments(String accessToken, String deptId) {
        List<FeishuDepts> depts = new ArrayList<>();
        Set<String> fetchedPageTokens = new HashSet<>();
        String pageToken = null;
        while (true) {
            FeishuDeptsResponse response = requestDepartmentList(accessToken, deptId, pageToken);
            if (response.getCode() != 0) {
                _logger.warn("Feishu department page request failed for department {} with code {} and message {}",
                        deptId, response.getCode(), response.getMessage());
                return depts;
            }
            FeishuDeptsData data = response.getData();
            if (data == null) {
                _logger.warn("Feishu department page for department {} has no data", deptId);
                return depts;
            }
            if (data.getItems() != null) {
                depts.addAll(data.getItems());
            }
            if (!data.isHas_more()) {
                return depts;
            }
            String nextPageToken = data.getPage_token();
            if (nextPageToken == null || nextPageToken.isBlank()) {
                _logger.warn("Feishu department page for department {} reports has_more without a page token", deptId);
                return depts;
            }
            if (!fetchedPageTokens.add(nextPageToken)) {
                _logger.warn("Feishu department page token {} repeated for department {}; stop pagination",
                        nextPageToken, deptId);
                return depts;
            }
            pageToken = nextPageToken;
        }
    }

    public FeishuDeptsResponse requestDepartment(String accessToken, String deptId) {
        return requestDepartment(baseUrl + ROOT_DEPT_PATH, deptId, accessToken);
    }

    public FeishuDeptsResponse requestDepartment(String url, String deptId, String access_token) {
        HttpRequestAdapter request = new HttpRequestAdapter();
        HashMap<String, String> headers = new HashMap<String, String>();
        headers.put("Authorization", AuthorizationHeaderUtils.createBearer(access_token));
        String responseBody = request.get(String.format(url, deptId), headers);
        FeishuDeptsResponse deptsResponse = JsonUtils.stringToObject(responseBody, FeishuDeptsResponse.class);

        _logger.trace("response : " + responseBody);

        return deptsResponse;
    }

    public SynchroRelated buildSynchroRelated(Organizations org, FeishuDepts dept) {
        return new SynchroRelated(
                org.getId(),
                org.getOrgName(),
                org.getOrgName(),
                Organizations.CLASS_TYPE,
                synchronizer.getId(),
                synchronizer.getName(),
                dept.getOpen_department_id(),
                dept.getName(),
                dept.getDepartment_id(),
                dept.getParent_department_id(),
                synchronizer.getInstId());
    }

    public Organizations buildOrganization(FeishuDepts dept, SynchroRelated synchroRelatedParent) {

        Organizations org = new Organizations();
        org.setOrgCode(dept.getDepartment_id() + "");
        org.setOrgName(dept.getName());
        org.setFullName(dept.getName());
        org.setParentId(synchroRelatedParent.getObjectId());
        org.setParentName(synchroRelatedParent.getObjectName());
        org.setSortIndex(Integer.parseInt(dept.getOrder()));
        org.setInstId(this.synchronizer.getInstId());
        org.setStatus(ConstsStatus.ACTIVE);
        org.setDescription("Feishu");
        return org;
    }

    public Organizations buildOrganizationByFieldMap(FeishuDepts dept, SynchroRelated synchroRelatedParent) {
        Map<String, String> fieldMap = getFiledMap(Long.parseLong(synchronizer.getId()));
        Organizations org = new Organizations();
        for (Map.Entry<String, String> entry : fieldMap.entrySet()) {
            String orgProperty = entry.getKey();
            String sourceProperty = entry.getValue();
            try {
                Object sourceValue = null;

                if (hasField(dept.getClass(), sourceProperty)) {
                    sourceValue = getFieldValue(dept, sourceProperty);
                } else if (synchroRelatedParent != null && hasField(SynchroRelated.class, sourceProperty)) {
                    sourceValue = getFieldValue(synchroRelatedParent, sourceProperty);
                }
                if (sourceValue != null) {
                    setFieldValue(org, orgProperty, sourceValue);
                }
            } catch (NoSuchMethodException | InvocationTargetException | IllegalAccessException e) {
                _logger.error("Failed to map organization field '{}' from '{}'", orgProperty, sourceProperty, e);
                throw new IllegalStateException(
                        "Failed to map organization field '" + orgProperty + "' from '" + sourceProperty + "'", e);
            }
        }

        // These attributes are handled specially and must not appear in field mappings.
        try {
            setFieldValue(org, "instId", this.synchronizer.getInstId());
            setFieldValue(org, "status", ConstsStatus.ACTIVE);
            setFieldValue(org, "description", "Feishu");
            org.setType("department");
        } catch (NoSuchMethodException | InvocationTargetException | IllegalAccessException e) {
            _logger.error("Failed to apply fixed Feishu organization attributes", e);
            throw new IllegalStateException("Failed to apply fixed Feishu organization attributes", e);
        }
        return org;
    }

    public Map<String, String> getFiledMap(Long jobId) {
        Map<String, String> filedMap = new HashMap<>();
        List<SynchroAssociation> syncJobConfigFieldList = synchroAssociationService.findBySyncId(jobId);
        for (SynchroAssociation element : syncJobConfigFieldList) {
            if (Integer.parseInt(element.getObjectType()) == ORG_TYPE.intValue()) {
                filedMap.put(element.getTargetField(), element.getSourceField());
            }
        }
        return filedMap;
    }

    public String getAccess_token() {
        return access_token;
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
