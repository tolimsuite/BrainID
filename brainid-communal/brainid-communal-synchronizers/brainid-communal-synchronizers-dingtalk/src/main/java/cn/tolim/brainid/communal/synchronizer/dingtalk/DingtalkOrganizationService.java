package cn.tolim.brainid.communal.synchronizer.dingtalk;

import cn.tolim.brainid.communal.core.constant.auth.ConstsStatus;
import cn.tolim.brainid.communal.data.idm.entity.Organizations;
import cn.tolim.brainid.communal.data.synchronizer.entity.SynchroAssociation;
import cn.tolim.brainid.communal.data.synchronizer.entity.SynchroRelated;
import cn.tolim.brainid.communal.synchronizer.core.contract.AbstractSynchronizerService;
import cn.tolim.brainid.communal.synchronizer.core.contract.ISynchronizerService;
import com.dingtalk.api.DefaultDingTalkClient;
import com.dingtalk.api.request.OapiV2DepartmentGetRequest;
import com.dingtalk.api.request.OapiV2DepartmentListsubRequest;
import com.dingtalk.api.response.OapiV2DepartmentGetResponse;
import com.dingtalk.api.response.OapiV2DepartmentListsubResponse;
import com.dingtalk.api.response.OapiV2DepartmentListsubResponse.DeptBaseResponse;
import com.taobao.api.ApiException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.lang.reflect.InvocationTargetException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.concurrent.LinkedBlockingQueue;

import static cn.tolim.brainid.communal.synchronizer.core.support.FieldUtil.*;

@Service
public class DingtalkOrganizationService extends AbstractSynchronizerService implements ISynchronizerService {
    final static Logger _logger = LoggerFactory.getLogger(DingtalkOrganizationService.class);

    private static final Integer ORG_TYPE = 2;
    public static final String DEFAULT_BASE_URL = "https://oapi.dingtalk.com";

    static Long ROOT_DEPT_ID = 1L;

    String baseUrl = DEFAULT_BASE_URL;
    String access_token;

    public DingtalkOrganizationService() {
    }

    public DingtalkOrganizationService(String baseUrl) {
        this.baseUrl = baseUrl;
    }

    @Override
    public void sync() {
        _logger.info("Sync Dingtalk Organizations ...");
        LinkedBlockingQueue<Long> deptsQueue = new LinkedBlockingQueue<Long>();
        deptsQueue.add(ROOT_DEPT_ID);
        try {
            Organizations rootOrganization = organizationsService.get(Organizations.ROOT_ORG_ID);
            OapiV2DepartmentGetResponse rootDeptRsp = requestDepartment(access_token, ROOT_DEPT_ID);
            _logger.debug("root dept   deptId {} , name {} ,  parentId {}"
                    , rootDeptRsp.getResult().getDeptId(),
                    rootDeptRsp.getResult().getName(),
                    rootDeptRsp.getResult().getParentId());
            SynchroRelated rootSynchroRelated = buildSynchroRelated(rootOrganization,
                    rootDeptRsp.getResult().getDeptId() + "",
                    rootDeptRsp.getResult().getName(),
                    rootDeptRsp.getResult().getParentId() + "");

            synchroRelatedService.updateSynchroRelated(
                    this.synchronizer, rootSynchroRelated, Organizations.CLASS_TYPE);

            while (deptsQueue.element() != null) {
                OapiV2DepartmentListsubResponse rsp = requestDepartmentList(access_token, deptsQueue.poll());

                for (DeptBaseResponse dept : rsp.getResult()) {
                    _logger.debug("dept  deptId {} , name {} ,  parentId {} ",
                            dept.getDeptId(),
                            dept.getName(),
                            dept.getParentId());

                    deptsQueue.add(dept.getDeptId());

                    SynchroRelated synchroRelated =
                            synchroRelatedService.findByOriginId(
                                    this.synchronizer, dept.getDeptId() + "", Organizations.CLASS_TYPE);
                    SynchroRelated synchroRelatedParent =
                            synchroRelatedService.findByOriginId(
                                    this.synchronizer, dept.getParentId() + "", Organizations.CLASS_TYPE);
                    Organizations organization = buildOrgByFieldMap(dept, synchroRelatedParent);
                    if (synchroRelated == null) {
                        organization.setId(organization.generateId());
                        organizationsService.insert(organization);
                        _logger.debug("Organizations : " + organization);

                        synchroRelated = buildSynchroRelated(organization,
                                dept.getDeptId() + "",
                                dept.getName(),
                                dept.getParentId() + "");

                    } else {
                        organization.setId(synchroRelated.getObjectId());
                        organizationsService.update(organization);
                    }

                    synchroRelatedService.updateSynchroRelated(
                            this.synchronizer, synchroRelated, Organizations.CLASS_TYPE);

                    _logger.debug("Organizations : " + organization);
                }
            }
        } catch (ApiException e) {
            _logger.error("Failed to synchronize Dingtalk organizations", e);
            throw new IllegalStateException("Failed to synchronize Dingtalk organizations", e);
        } catch (NoSuchElementException e) {
            _logger.debug("Sync Department successful .");
        }

    }

    public OapiV2DepartmentListsubResponse requestDepartmentList(String access_token, Long deptId) throws ApiException {
        DefaultDingTalkClient client = new DefaultDingTalkClient(baseUrl + "/topapi/v2/department/listsub");
        client.setNeedEnableLogger(false);
        OapiV2DepartmentListsubRequest req = new OapiV2DepartmentListsubRequest();
        req.setDeptId(deptId);
        req.setLanguage("zh_CN");
        OapiV2DepartmentListsubResponse rspDepts = client.execute(req, access_token);
        _logger.trace("response : " + rspDepts.getBody());
        return rspDepts;
    }

    public OapiV2DepartmentGetResponse requestDepartment(String access_token, Long deptId) throws ApiException {
        DefaultDingTalkClient client = new DefaultDingTalkClient(baseUrl + "/topapi/v2/department/get");
        client.setNeedEnableLogger(false);
        OapiV2DepartmentGetRequest req = new OapiV2DepartmentGetRequest();
        req.setDeptId(deptId);
        req.setLanguage("zh_CN");
        OapiV2DepartmentGetResponse rspDepts = client.execute(req, access_token);
        _logger.trace("response : " + rspDepts.getBody());
        return rspDepts;
    }

    public SynchroRelated buildSynchroRelated(Organizations organization, String deptId, String name, String parentId) {
        return new SynchroRelated(
                organization.getId(),
                organization.getOrgName(),
                organization.getOrgName(),
                Organizations.CLASS_TYPE,
                synchronizer.getId(),
                synchronizer.getName(),
                deptId + "",
                name,
                "",
                parentId,
                synchronizer.getInstId());
    }

    public Organizations buildOrganization(DeptBaseResponse dept, SynchroRelated synchroRelatedParent) {

        Organizations org = new Organizations();
        org.setId(dept.getDeptId() + "");
        org.setOrgCode(dept.getDeptId() + "");
        org.setOrgName(dept.getName());
        org.setParentCode(dept.getParentId() + "");
        if (synchroRelatedParent != null) {
            org.setParentId(synchroRelatedParent.getObjectId());
            org.setParentName(synchroRelatedParent.getObjectName());
        }
        org.setInstId(this.synchronizer.getInstId());
        org.setStatus(ConstsStatus.ACTIVE);
        org.setDescription("dingtalk");
        return org;
    }

    public Organizations buildOrgByFieldMap(DeptBaseResponse dept, SynchroRelated synchroRelatedParent) {
        Organizations org = new Organizations();
        Map<String, String> fieldMap = getFieldMap(Long.parseLong(synchronizer.getId()));

        for (Map.Entry<String, String> entry : fieldMap.entrySet()) {
            String orgProperty = entry.getKey();
            String sourceProperty = entry.getValue();
            try {
                Object sourceValue = null;

                if (hasField(DeptBaseResponse.class, sourceProperty)) {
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
        org.setType("department");
        org.setInstId(this.synchronizer.getInstId());
        org.setStatus(ConstsStatus.ACTIVE);
        org.setDescription("dingtalk");
        return org;
    }

    public Map<String, String> getFieldMap(Long jobId) {
        Map<String, String> FieldMap = new HashMap<>();
        List<SynchroAssociation> syncJobConfigFieldList = synchroAssociationService.findBySyncId(jobId);
        for (SynchroAssociation element : syncJobConfigFieldList) {
            if (Integer.parseInt(element.getObjectType()) == ORG_TYPE.intValue()) {
                FieldMap.put(element.getTargetField(), element.getSourceField());
            }
        }
        return FieldMap;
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
